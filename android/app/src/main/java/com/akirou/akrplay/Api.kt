package com.akirou.akrplay

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val BASE = "https://akrm.akirou.workers.dev"

class ApiException(message: String, val code: Int) : Exception(message)

data class GameView(
    val id: String,
    val name: String,
    val ver: Int,
    val fen: String,
    val turn: String,
    val human: String,
    val legal: List<String>,
    val check: Boolean,
    val lastUci: String?,
    val moves: List<String>,
    val over: Boolean,
    val result: String,
    val reason: String,
    val say: String,
    val mode: String = "",
    val nameW: String = "",
    val nameB: String = "",
)

data class GameSummary(
    val id: String,
    val name: String,
    val human: String,
    val turn: String,
    val over: Boolean,
    val result: String,
    val reason: String,
    val n: Int,
    val u: Long,
    val mode: String = "",
    val nameW: String = "",
    val nameB: String = "",
)

private fun strings(a: JSONArray?): List<String> {
    if (a == null) return emptyList()
    return List(a.length()) { a.getString(it) }
}

private fun JSONObject.toView(): GameView {
    val last = optJSONObject("last")
    return GameView(
        id = getString("id"),
        name = optString("name"),
        ver = optInt("ver"),
        fen = getString("fen"),
        turn = getString("turn"),
        human = getString("human"),
        legal = strings(optJSONArray("legal")),
        check = optBoolean("check"),
        lastUci = last?.optString("u"),
        moves = strings(optJSONArray("moves")),
        over = optBoolean("over"),
        result = optString("result"),
        reason = optString("reason"),
        say = optString("say"),
        mode = optString("mode"),
        nameW = optJSONObject("names")?.optString("w").orEmpty(),
        nameB = optJSONObject("names")?.optString("b").orEmpty(),
    )
}

private fun JSONObject.toSummary(): GameSummary = GameSummary(
    id = getString("id"),
    name = optString("name"),
    human = getString("human"),
    turn = getString("turn"),
    over = optBoolean("over"),
    result = optString("result"),
    reason = optString("reason"),
    n = optInt("n"),
    u = optLong("u"),
    mode = optString("mode"),
    nameW = optJSONObject("names")?.optString("w").orEmpty(),
    nameB = optJSONObject("names")?.optString("b").orEmpty(),
)

object Api {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()
    private val JSON_TYPE = "application/json".toMediaType()

    var token: String = ""

    // Trades the Firebase ID token for this player's own game token (also what their AI uses).
    suspend fun link(idToken: String): String {
        val req = Request.Builder()
            .url(BASE + "/game/link")
            .header("Authorization", "Bearer $idToken")
            .post("{}".toRequestBody(JSON_TYPE))
            .build()
        return exec(req).getString("token")
    }

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        val b = Request.Builder().url(BASE + path).header("Authorization", "Bearer $token")
        when (method) {
            "POST" -> b.post((body ?: JSONObject()).toString().toRequestBody(JSON_TYPE))
            "DELETE" -> b.delete()
            else -> b.get()
        }
        return exec(b.build())
    }

    private suspend fun exec(req: Request): JSONObject = suspendCancellableCoroutine { cont ->
        val c = http.newCall(req)
        cont.invokeOnCancellation { c.cancel() }
        c.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { r ->
                    val txt = r.body?.string().orEmpty()
                    val j = try {
                        JSONObject(txt)
                    } catch (e: Exception) {
                        JSONObject()
                    }
                    if (!cont.isActive) return
                    if (r.isSuccessful) cont.resume(j)
                    else cont.resumeWithException(ApiException(j.optString("error", "Error ${r.code}"), r.code))
                }
            }
        })
    }

    private fun parseList(j: JSONObject): List<GameSummary> {
        val a = j.optJSONArray("games") ?: JSONArray()
        return List(a.length()) { a.getJSONObject(it).toSummary() }
    }

    fun cachedList(): List<GameSummary>? = try {
        val s = Store.gamesCache
        if (s.isBlank()) null else parseList(JSONObject(s))
    } catch (e: Exception) {
        null
    }

    suspend fun list(): List<GameSummary> {
        val j = call("GET", "/game/list")
        Store.gamesCache = j.toString()
        return parseList(j)
    }

    suspend fun create(side: String, name: String, mode: String = "", whiteAi: String = "", blackAi: String = ""): GameView {
        val b = JSONObject().put("kind", "chess").put("side", side).put("name", name)
        if (mode == "ava") b.put("mode", "ava").put("names", JSONObject().put("w", whiteAi).put("b", blackAi))
        return call("POST", "/game/new", b).toView()
    }

    suspend fun state(id: String, since: Int, wait: Int): GameView =
        call("GET", "/game/state?id=$id&since=$since&wait=$wait").toView()

    suspend fun move(id: String, uci: String): GameView =
        call("POST", "/game/move", JSONObject().put("id", id).put("move", uci)).toView()

    suspend fun resign(id: String): GameView =
        call("POST", "/game/resign", JSONObject().put("id", id)).toView()

    suspend fun delete(id: String) {
        call("DELETE", "/game?id=$id")
    }
}
