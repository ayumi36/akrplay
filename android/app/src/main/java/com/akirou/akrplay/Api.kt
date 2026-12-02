package com.akirou.akrplay

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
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

// A player seat in a game: display name, photo URL and whether someone has taken it.
data class Person(val name: String = "", val photo: String = "", val joined: Boolean = false)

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
    val ai: String = "",
    val plW: Person = Person(),
    val plB: Person = Person(),
    val waiting: Boolean = false,
    val ajW: Boolean = false,
    val ajB: Boolean = false,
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
    val ai: String = "",
    val plW: Person = Person(),
    val plB: Person = Person(),
    val waiting: Boolean = false,
)

data class GameToken(val token: String, val side: String, val game: GameView)

// The other player's seat (in PvP) from your point of view.
fun GameView.opp(): Person = if (human == "w") plB else plW

private fun strings(a: JSONArray?): List<String> {
    if (a == null) return emptyList()
    return List(a.length()) { a.getString(it) }
}

private fun JSONObject?.toPerson(): Person =
    if (this == null) Person() else Person(optString("n"), optString("p"), optBoolean("j"))

private fun JSONObject.toView(): GameView {
    val last = optJSONObject("last")
    val pl = optJSONObject("pl")
    val aj = optJSONObject("aj")
    return GameView(
        id = getString("id"),
        name = optString("name"),
        ver = optInt("ver"),
        fen = getString("fen"),
        turn = getString("turn"),
        human = optString("human"),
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
        ai = optString("ai"),
        plW = pl?.optJSONObject("w").toPerson(),
        plB = pl?.optJSONObject("b").toPerson(),
        waiting = optBoolean("waiting"),
        ajW = (aj?.optInt("w") ?: 0) == 1,
        ajB = (aj?.optInt("b") ?: 0) == 1,
    )
}

private fun JSONObject.toSummary(): GameSummary {
    val pl = optJSONObject("pl")
    return GameSummary(
        id = getString("id"),
        name = optString("name"),
        human = optString("human"),
        turn = getString("turn"),
        over = optBoolean("over"),
        result = optString("result"),
        reason = optString("reason"),
        n = optInt("n"),
        u = optLong("u"),
        mode = optString("mode"),
        nameW = optJSONObject("names")?.optString("w").orEmpty(),
        nameB = optJSONObject("names")?.optString("b").orEmpty(),
        ai = optString("ai"),
        plW = pl?.optJSONObject("w").toPerson(),
        plB = pl?.optJSONObject("b").toPerson(),
        waiting = optBoolean("waiting"),
    )
}

object Api {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()
    private val JSON_TYPE = "application/json".toMediaType()

    private val linkLock = Mutex()

    // The server only accepts its own akr_game_ tokens, not a raw Firebase ID token. So the
    // Firebase ID token is traded once at /game/link for one, which is kept on the phone and
    // re-fetched only when the server rejects it (the link route allows 5 per hour).
    private suspend fun gameToken(force: Boolean): String = linkLock.withLock {
        val u = AuthRepo.auth.currentUser ?: throw ApiException("You are signed out.", 401)
        if (!force) {
            val saved = Store.linkTokenFor(u.uid)
            if (saved.isNotEmpty()) return@withLock saved
        }
        val fb = u.getIdToken(force).await().token ?: throw ApiException("Sign-in expired.", 401)
        val j = exec(
            Request.Builder().url(BASE + "/game/link").header("Authorization", "Bearer $fb")
                .post("{}".toRequestBody(JSON_TYPE)).build(),
        )
        val t = j.optString("token")
        if (t.isBlank()) throw ApiException("Could not link your account.", 500)
        Store.setLinkToken(u.uid, t)
        t
    }

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject =
        try {
            callOnce(method, path, body, false)
        } catch (e: ApiException) {
            if (e.code == 401) {
                Store.clearLinkToken()
                callOnce(method, path, body, true)
            } else {
                throw e
            }
        }

    private suspend fun callOnce(method: String, path: String, body: JSONObject?, force: Boolean): JSONObject {
        val b = Request.Builder().url(BASE + path).header("Authorization", "Bearer ${gameToken(force)}")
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

    // Downloads a profile photo (blocking, call it from an IO dispatcher).
    fun fetchImage(url: String): ImageBitmap? = try {
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) null else r.body?.byteStream()?.let { BitmapFactory.decodeStream(it)?.asImageBitmap() }
        }
    } catch (e: Exception) {
        null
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

    // mode: "" = you vs an AI (its token is minted separately), "ava" = AI vs AI, "pvp" = a room with a code.
    suspend fun create(
        side: String,
        name: String,
        mode: String = "",
        whiteAi: String = "",
        blackAi: String = "",
        ai: String = "",
    ): GameView {
        val b = JSONObject().put("kind", "chess").put("side", side).put("name", name).put("pname", Store.playerName)
        when (mode) {
            "ava" -> b.put("mode", "ava").put("names", JSONObject().put("w", whiteAi).put("b", blackAi))
            "pvp" -> b.put("mode", "pvp")
            else -> b.put("ai", ai)
        }
        return call("POST", "/game/new", b).toView()
    }

    suspend fun join(code: String): GameView =
        call("POST", "/game/join", JSONObject().put("id", code.trim().lowercase()).put("pname", Store.playerName)).toView()

    // Mints the token for one AI seat of this match. side "" = the AI seat of a you-vs-AI game.
    suspend fun token(id: String, side: String, name: String): GameToken {
        val j = call("POST", "/game/token", JSONObject().put("id", id).put("side", side).put("name", name))
        return GameToken(j.getString("token"), j.optString("side"), j.getJSONObject("game").toView())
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
