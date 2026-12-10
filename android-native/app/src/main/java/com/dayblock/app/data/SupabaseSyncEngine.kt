package com.dayblock.app.data

import com.dayblock.app.model.SyncStatus
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Native Supabase REST + Realtime WebSocket client for `public.dayblock_items`.
 * Keeps Android APK and web app synced in real time over Phoenix Channels.
 */
class SupabaseSyncEngine(private val store: DayblockStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val refCounter = AtomicInteger(1)

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null

    fun connect() {
        val sync = store.state.value.sync
        if (!sync.enabled || sync.supabaseUrl.isBlank() || sync.supabaseAnonKey.isBlank()) {
            disconnect()
            store.setSyncStatus(SyncStatus.LOCAL)
            return
        }
        store.setSyncStatus(SyncStatus.SYNCING)
        scope.launch {
            pullAll()
            openRealtimeSocket()
        }
    }

    fun reconnect() {
        disconnect()
        connect()
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        webSocket?.close(1000, "Disconnected")
        webSocket = null
    }

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().trimEnd('/').removeSuffix("/rest/v1").trimEnd('/')

    private fun Request.Builder.withSupabaseAuth(key: String): Request.Builder {
        addHeader("apikey", key)
        // Only legacy JWT anon keys go in Authorization: Bearer; sb_publishable_ keys use apikey only.
        if (!key.startsWith("sb_publishable_")) {
            addHeader("Authorization", "Bearer $key")
        }
        return this
    }

    fun pullAll() {
        val sync = store.state.value.sync
        if (!sync.enabled || sync.supabaseUrl.isBlank() || sync.supabaseAnonKey.isBlank()) return
        val base = normalizeBaseUrl(sync.supabaseUrl)
        val ws = sync.workspaceId.ifBlank { "default" }
        val url = "$base/rest/v1/dayblock_items?workspace_id=eq.$ws&select=*"

        val req = Request.Builder()
            .url(url)
            .withSupabaseAuth(sync.supabaseAnonKey)
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val arr = JSONArray(body)
                val list = mutableListOf<RemoteRow>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(
                        RemoteRow(
                            workspaceId = o.optString("workspace_id", ws),
                            entityType = o.optString("entity_type"),
                            id = o.optString("id"),
                            payload = o.optJSONObject("payload"),
                            deleted = o.optBoolean("deleted", false),
                            updatedAt = o.optString("updated_at")
                        )
                    )
                }
                store.applyRemoteRows(list)
                store.setSyncStatus(SyncStatus.LIVE)
            }
        }.onFailure { err ->
            store.setSyncStatus(SyncStatus.ERROR, err.message ?: "Sync pull failed")
        }
    }

    fun pushAllLocal() {
        val s = store.state.value
        val sync = s.sync
        if (!sync.enabled || sync.supabaseUrl.isBlank() || sync.supabaseAnonKey.isBlank()) return
        val ws = sync.workspaceId.ifBlank { "default" }
        val rows = JSONArray()

        s.todos.forEach { t ->
            rows.put(buildRowJson(ws, "todos", t.id, store.todoToJson(t), false, t.updatedAt))
        }
        s.reminders.forEach { r ->
            rows.put(buildRowJson(ws, "reminders", r.id, store.reminderToJson(r), false, r.updatedAt))
        }
        s.reminderLogs.forEach { (date, map) ->
            map.forEach { (rid, done) ->
                if (done) {
                    val lid = "${date}__$rid"
                    val payload = JSONObject().apply {
                        put("id", lid)
                        put("date", date)
                        put("reminderId", rid)
                        put("completed", true)
                    }
                    rows.put(buildRowJson(ws, "reminder_logs", lid, payload, false, DateUtils.nowIso()))
                }
            }
        }
        s.focusSessions.forEach { f ->
            rows.put(buildRowJson(ws, "focus_sessions", f.id, store.focusToJson(f), false, f.createdAt))
        }
        s.dailyNotes.forEach { (date, note) ->
            rows.put(buildRowJson(ws, "daily_notes", date, store.noteToJson(date, note), false, note.updatedAt))
        }

        if (rows.length() == 0) return
        scope.launch { upsertRows(rows) }
    }

    fun pushEntity(entityType: String, id: String, payload: JSONObject) {
        val sync = store.state.value.sync
        if (!sync.enabled || sync.supabaseUrl.isBlank()) return
        val ws = sync.workspaceId.ifBlank { "default" }
        val arr = JSONArray().put(buildRowJson(ws, entityType, id, payload, false, DateUtils.nowIso()))
        scope.launch { upsertRows(arr) }
    }

    fun deleteEntity(entityType: String, id: String) {
        val sync = store.state.value.sync
        if (!sync.enabled || sync.supabaseUrl.isBlank()) return
        val ws = sync.workspaceId.ifBlank { "default" }
        val arr = JSONArray().put(buildRowJson(ws, entityType, id, null, true, DateUtils.nowIso()))
        scope.launch { upsertRows(arr) }
    }

    private fun buildRowJson(
        ws: String,
        entityType: String,
        id: String,
        payload: JSONObject?,
        deleted: Boolean,
        updatedAt: String
    ): JSONObject = JSONObject().apply {
        put("workspace_id", ws)
        put("entity_type", entityType)
        put("id", id)
        put("payload", payload ?: JSONObject.NULL)
        put("deleted", deleted)
        put("updated_at", updatedAt.ifBlank { DateUtils.nowIso() })
    }

    private fun upsertRows(rows: JSONArray) {
        val sync = store.state.value.sync
        val base = normalizeBaseUrl(sync.supabaseUrl)
        val url = "$base/rest/v1/dayblock_items?on_conflict=workspace_id,entity_type,id"
        val req = Request.Builder()
            .url(url)
            .withSupabaseAuth(sync.supabaseAnonKey)
            .addHeader("Prefer", "resolution=merge-duplicates")
            .post(rows.toString().toRequestBody(jsonMedia))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                store.setSyncStatus(SyncStatus.LIVE)
            }
        }.onFailure { err ->
            store.setSyncStatus(SyncStatus.ERROR, err.message ?: "Push failed")
        }
    }

    private fun openRealtimeSocket() {
        val sync = store.state.value.sync
        val base = normalizeBaseUrl(sync.supabaseUrl)
            .replace("https://", "wss://")
            .replace("http://", "ws://")
        val wsUrl = "$base/realtime/v1/websocket?apikey=${sync.supabaseAnonKey}&vsn=1.0.0"
        val wsKey = sync.workspaceId.ifBlank { "default" }

        val req = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val topic = "realtime:public:dayblock_items:workspace_id=eq.$wsKey"
                val refId = refCounter.getAndIncrement().toString()
                val joinMsg = JSONObject().apply {
                    put("topic", topic)
                    put("event", "phx_join")
                    put("ref", refId)
                    put("join_ref", refId)
                    put("payload", JSONObject().apply {
                        put("config", JSONObject().apply {
                            put("postgres_changes", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("event", "*")
                                    put("schema", "public")
                                    put("table", "dayblock_items")
                                    put("filter", "workspace_id=eq.$wsKey")
                                })
                            })
                        })
                    })
                }
                webSocket.send(joinMsg.toString())
                store.setSyncStatus(SyncStatus.LIVE)

                heartbeatJob?.cancel()
                heartbeatJob = scope.launch {
                    while (isActive) {
                        delay(25_000)
                        val hb = JSONObject().apply {
                            put("topic", "phoenix")
                            put("event", "heartbeat")
                            put("payload", JSONObject())
                            put("ref", refCounter.getAndIncrement().toString())
                        }
                        webSocket.send(hb.toString())
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching {
                    val msg = JSONObject(text)
                    if (msg.optString("event") == "postgres_changes") {
                        val dataObj = msg.optJSONObject("payload")?.optJSONObject("data") ?: return
                        val rec = dataObj.optJSONObject("record") ?: dataObj.optJSONObject("old_record") ?: return
                        val remote = RemoteRow(
                            workspaceId = rec.optString("workspace_id", wsKey),
                            entityType = rec.optString("entity_type"),
                            id = rec.optString("id"),
                            payload = rec.optJSONObject("payload"),
                            deleted = rec.optBoolean("deleted", false),
                            updatedAt = rec.optString("updated_at")
                        )
                        store.applyRemoteRows(listOf(remote))
                        store.setSyncStatus(SyncStatus.LIVE)
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                store.setSyncStatus(SyncStatus.ERROR, t.message ?: "Realtime dropped")
            }
        })
    }
}
