package org.openlearntube

import org.json.JSONTokener
import org.json.JSONObject
import org.json.JSONException

/** Only enums and numeric HTTP codes from this classifier may enter diagnostic logs. */
internal enum class Gate { HTTP, LOGIN_REQUIRED, AGE_CHECK_REQUIRED, LEGACY_MARKER }
internal enum class Detail { UNSPECIFIED, BOT_CONFIRMATION, AGE_CONFIRMATION }
internal enum class Shape { NONE, OBJECT, PAGE_PLAYER, UNKNOWN }
internal data class Decision(val gate: Gate, val detail: Detail = Detail.UNSPECIFIED, val shape:Shape=Shape.NONE, val playerOk:Boolean=false)
internal object SourceGate {
    private val marker = Regex("""["]status["]\s*:\s*["](LOGIN_REQUIRED|AGE_CHECK_REQUIRED)["]""")
    private val pagePlayer=Regex("""(?:var\s+ytInitialPlayerResponse|window\["ytInitialPlayerResponse"\])\s*=\s*(?=\{)""")
    fun http(code:Int) = if(code==401 || code==403 || code==429) Decision(Gate.HTTP) else null
    fun classify(body:String,inspectPlayer:Boolean=true):Decision? {
        if(!inspectPlayer && !body.contains("LOGIN_REQUIRED") && !body.contains("AGE_CHECK_REQUIRED")) return null
        val objectBody=body.trimStart().startsWith("{")
        val start=if(!objectBody) pagePlayer.find(body)?.range?.last?.plus(1) else null
        val json=try { when { objectBody -> JSONObject(body); start!=null -> JSONTokener(body.substring(start)).nextValue() as? JSONObject; else -> null } } catch(_:JSONException) { null }
        val shape=when { json==null -> Shape.UNKNOWN; objectBody -> Shape.OBJECT; else -> Shape.PAGE_PLAYER }
        val states=listOfNotNull(json?.optJSONObject("playabilityStatus"),json?.optJSONObject("playerResponse")?.optJSONObject("playabilityStatus"))
        for(state in states) {
            val gate=when(state.optString("status")) {
                "LOGIN_REQUIRED" -> Gate.LOGIN_REQUIRED
                "AGE_CHECK_REQUIRED" -> Gate.AGE_CHECK_REQUIRED
                else -> continue
            }
            val reason=state.optString("reason").orEmpty().lowercase()
            val detail=when {
                reason.contains("not a bot") || reason.contains("not a robot") -> Detail.BOT_CONFIRMATION
                gate==Gate.AGE_CHECK_REQUIRED -> Detail.AGE_CONFIRMATION
                else -> Detail.UNSPECIFIED
            }
            return Decision(gate,detail,shape)
        }
        if(!marker.containsMatchIn(body)) return null
        // Only dismiss a marker positively located in descriptive JSON metadata.
        // Unrecognised envelopes and HTML with unexplained markers still fail closed.
        val metadata=json?.optJSONObject("metadata")
        if(shape==Shape.OBJECT && metadata?.optString("status") in setOf("LOGIN_REQUIRED","AGE_CHECK_REQUIRED")) {
            // Only ignore this specific descriptive field, never a different nested decision.
            metadata?.remove("status")
            if(!marker.containsMatchIn(json.toString())) return null
        }
        return Decision(Gate.LEGACY_MARKER,shape=shape,playerOk=states.any{it.optString("status")=="OK"})
    }
}
