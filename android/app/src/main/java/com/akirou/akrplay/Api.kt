package com.akirou.akrplay

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.suspendCancellableCoroutine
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

class ApiException(message: String, val code: Int, val kind: String = "") : Exception(message)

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
    val chat: List<String> = emptyList(),
    val kind: String = "chess",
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
    val kind: String = "chess",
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
        chat = strings(optJSONArray("chat")),
        kind = optString("kind").ifBlank { "chess" },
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
        kind = optString("kind").ifBlank { "chess" },
    )
}

object Api {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()
    private val JSON_TYPE = "application/json".toMediaType()

    // The signed-in player's Firebase ID token. The server verifies it and knows who you are,
    // so no pasting and no shared token.
    private suspend fun idToken(force: Boolean): String {
        val u = AuthRepo.auth.currentUser ?: throw ApiException("You are signed out.", 401)
        return u.getIdToken(force).await().token ?: throw ApiException("Sign-in expired.", 401)
    }

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject =
        try {
            callOnce(method, path, body, false)
        } catch (e: ApiException) {
            if (e.code == 401) callOnce(method, path, body, true) else throw e
        }

    private suspend fun callOnce(method: String, path: String, body: JSONObject?, force: Boolean): JSONObject {
        val b = Request.Builder().url(BASE + path).header("Authorization", "Bearer ${idToken(force)}")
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
                    else cont.resumeWithException(ApiException(j.optString("error", "Error ${r.code}"), r.code, j.optString("code")))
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
        // Checkers was removed from the app, so games of that kind still on the server are not listed
        return List(a.length()) { a.getJSONObject(it).toSummary() }.filter { it.kind != "checkers" }
    }

    private const val PAGE = 60

    // True while the server still has games older than the ones kept on this phone.
    var hasMore by mutableStateOf(false)
        private set

    private var mem: JSONObject? = null

    private fun uid(): String = AuthRepo.auth.currentUser?.uid.orEmpty()

    // Every game loaded so far, only if it belongs to the signed-in player.
    private fun cache(): JSONObject? {
        val c = mem ?: try {
            JSONObject(Store.readGames())
        } catch (e: Exception) {
            return null
        }
        mem = c
        return c.takeIf { it.optString("uid") == uid() }
    }

    private fun rows(j: JSONObject?): List<JSONObject> {
        val a = j?.optJSONArray("games") ?: return emptyList()
        return List(a.length()) { a.getJSONObject(it) }
    }

    private fun save(games: List<JSONObject>, more: Boolean, owner: String): JSONObject {
        val j = JSONObject().put("uid", owner).put("more", more).put("games", JSONArray(games))
        val s = j.toString()
        if (s != mem?.toString()) Store.writeGames(s)
        mem = j
        hasMore = more
        return j
    }

    // Puts the newest page on top of the older games already on the phone.
    private fun merge(page: JSONObject, owner: String): JSONObject {
        val fresh = rows(page)
        var more = page.optBoolean("more")
        var older = emptyList<JSONObject>()
        val prev = cache()
        if (more && prev != null) {
            val ids = fresh.map { it.optString("id") }.toSet()
            val old = rows(prev)
            // No shared game means too much changed to join the two without a gap, so start over.
            if (old.any { it.optString("id") in ids }) {
                val oldest = fresh.minOf { it.optLong("u") }
                older = old.filter { it.optLong("u") < oldest && it.optString("id") !in ids }
                if (older.isNotEmpty()) more = prev.optBoolean("more")
            }
        }
        return save(fresh + older, more, owner)
    }

    fun cachedList(): List<GameSummary>? = cache()?.let {
        hasMore = it.optBoolean("more")
        parseList(it)
    }

    suspend fun list(): List<GameSummary> {
        val owner = uid()
        return parseList(merge(call("GET", "/game/list?limit=$PAGE"), owner))
    }

    // Brings every older game onto the phone, so stats and all the lists are complete.
    suspend fun syncOlder(onPage: (List<GameSummary>) -> Unit) {
        while (hasMore) {
            val had = rows(cache()).size
            onPage(older(360))
            if (rows(cache()).size <= had) break
        }
    }

    // The next page of older games, added to the cache.
    suspend fun older(limit: Int = PAGE): List<GameSummary> {
        val owner = uid()
        val before = rows(cache()).minOfOrNull { it.optLong("u") } ?: return list()
        val j = call("GET", "/game/list?limit=$limit&before=$before")
        val have = rows(cache())
        val ids = have.map { it.optString("id") }.toSet()
        return parseList(save(have + rows(j).filter { it.optString("id") !in ids }, j.optBoolean("more"), owner))
    }

    // Push-style list: with a tag from the last answer the server holds the request until something
    // changes (or about 20s), so the feed needs no timer polling. An empty tag means "answer now".
    suspend fun listLive(tag: String): Pair<List<GameSummary>, String> {
        val q = if (tag.isEmpty()) "" else "&since=" + java.net.URLEncoder.encode(tag, "UTF-8") + "&wait=20"
        val owner = uid()
        val j = call("GET", "/game/list?limit=$PAGE$q")
        return parseList(merge(j, owner)) to j.optString("tag")
    }

    // mode: "" = you vs an AI (its token is minted separately), "ava" = AI vs AI, "pvp" = a room with a code.
    suspend fun create(
        side: String,
        name: String,
        mode: String = "",
        whiteAi: String = "",
        blackAi: String = "",
        ai: String = "",
        kind: String = "chess",
    ): GameView {
        val b = JSONObject().put("kind", kind).put("side", side).put("name", name).put("pname", Store.playerName)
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

    // Plays a move for an AI seat with that seat's token, the same MCP call an AI chat uses.
    suspend fun aiMove(id: String, uci: String, token: String) {
        val args = JSONObject().put("id", id).put("move", uci).put("token", token)
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", "tools/call")
            .put("params", JSONObject().put("name", "game_move").put("arguments", args))
        val j = exec(Request.Builder().url("$BASE/mcp").post(body.toString().toRequestBody(JSON_TYPE)).build())
        val result = j.optJSONObject("result")
        if (result == null || result.optBoolean("isError")) {
            val msg = result?.optJSONArray("content")?.optJSONObject(0)?.optString("text").orEmpty()
            throw ApiException(msg.ifBlank { "Stockfish move failed" }, 400)
        }
    }

    suspend fun undo(id: String): GameView =
        call("POST", "/game/undo", JSONObject().put("id", id)).toView()

    suspend fun resign(id: String): GameView =
        call("POST", "/game/resign", JSONObject().put("id", id)).toView()

    suspend fun delete(id: String) {
        call("DELETE", "/game?id=$id")
        cache()?.let { c -> save(rows(c).filter { it.optString("id") != id }, c.optBoolean("more"), uid()) }
    }
}
