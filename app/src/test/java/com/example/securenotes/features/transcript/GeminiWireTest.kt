package com.example.securenotes.features.transcript

import com.example.securenotes.features.transcript.data.GeminiWire
import com.example.securenotes.features.transcript.domain.AiAnswer
import com.example.securenotes.features.transcript.domain.AiFailure
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiWireTest {

    @Test
    fun requestWithSound_isOneValidJsonObject_whateverTheRequestSays() {
        val request = "Say \"hi\"\nthen stop \\ שלום"
        val whole = GeminiWire.beforeAudio("some-model", request) + "QUJD" + GeminiWire.AFTER_AUDIO

        val json = Json.parseToJsonElement(whole).jsonObject
        val input = json.getValue("input").jsonArray
        assertEquals("some-model", json.getValue("model").jsonPrimitive.content)
        assertEquals("text", input[0].jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals(request, input[0].jsonObject.getValue("text").jsonPrimitive.content)
        assertEquals("audio", input[1].jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals("audio/m4a", input[1].jsonObject.getValue("mime_type").jsonPrimitive.content)
        assertEquals("QUJD", input[1].jsonObject.getValue("data").jsonPrimitive.content)
    }

    @Test
    fun requestWithoutSound_hasOnlyTheText() {
        val json = Json.parseToJsonElement(GeminiWire.textOnly("m", "summarize: \"x\"")).jsonObject

        assertEquals(1, json.getValue("input").jsonArray.size)
        assertEquals("summarize: \"x\"", json.getValue("input").jsonArray[0].jsonObject.getValue("text").jsonPrimitive.content)
    }

    @Test
    fun answer_isTheTextOfTheModelOutput_piecesJoined() {
        val body = """
            {"id":"i1","status":"completed","steps":[
              {"type":"thought","content":[{"type":"text","text":"thinking"}]},
              {"type":"model_output","content":[{"type":"text","text":"שלום "},{"type":"text","text":"world"}]}
            ]}
        """.trimIndent()

        assertEquals(AiAnswer.Text("שלום world"), GeminiWire.parse(200, body))
        assertEquals("also when wrapped in a list", AiAnswer.Text("שלום world"), GeminiWire.parse(200, "[$body]"))
    }

    @Test
    fun answerWithoutText_isARefusal() {
        assertEquals(AiAnswer.Failure(AiFailure.REFUSED), GeminiWire.parse(200, """{"status":"failed","steps":[]}"""))
        assertEquals(
            "finished with nothing to say: an empty answer, not a failure",
            AiAnswer.Text(""),
            GeminiWire.parse(200, """{"status":"completed","steps":[{"type":"thought"}]}"""),
        )
        assertEquals(AiAnswer.Failure(AiFailure.REFUSED), GeminiWire.parse(200, "not json"))
    }

    @Test
    fun failures_areToldApart() {
        fun failure(code: Int, body: String = """{"error":{"code":"x","message":"m"}}""") =
            (GeminiWire.parse(code, body) as AiAnswer.Failure).reason

        assertEquals(AiFailure.BAD_KEY, failure(401))
        assertEquals(AiFailure.BAD_KEY, failure(403))
        // What the service really answered to a made-up key on 27/11/2026.
        assertEquals(
            AiFailure.BAD_KEY,
            failure(400, """[{"error":{"code":400,"status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}]"""),
        )
        assertEquals(AiFailure.LIMIT_REACHED, failure(429))
        assertEquals(AiFailure.TOO_LARGE, failure(413))
        assertEquals(AiFailure.BUSY, failure(503))
        // What a busy model really answered on 27/11/2026.
        assertEquals(AiFailure.BUSY, failure(503, """{"error":{"message":"high demand","code":"service_unavailable"}}"""))
        assertEquals(AiFailure.UNKNOWN, failure(400))
        assertEquals(AiFailure.UNKNOWN, failure(404, "<html>"))
    }
}
