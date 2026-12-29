package com.tanin.novakeyboard

import android.content.Context
import org.mozilla.javascript.Context as RhinoContext
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

/**
 * Offline Avro phonetic conversion using the MPL-1.1-licensed parser bundled in assets.
 */
object Avro {
    @Volatile private var scope: Scriptable? = null

    @Synchronized
    fun convert(context: Context, input: String): String {
        if (input.isEmpty()) return ""
        val cx = RhinoContext.enter()
        try {
            cx.optimizationLevel = -1
            var scriptScope = scope
            if (scriptScope == null) {
                scriptScope = cx.initStandardObjects()
                val source = context.applicationContext.assets.open("avro-lib-v1.1.4.min.js")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                cx.evaluateString(scriptScope, source, "avro-lib-v1.1.4.min.js", 1, null)
                scope = scriptScope
            }
            val omicron = ScriptableObject.getProperty(scriptScope, "OmicronLab") as Scriptable
            val avro = ScriptableObject.getProperty(omicron, "Avro") as Scriptable
            val phonetic = ScriptableObject.getProperty(avro, "Phonetic") as Scriptable
            val parse = ScriptableObject.getProperty(phonetic, "parse") as Function
            return RhinoContext.toString(parse.call(cx, scriptScope, phonetic, arrayOf(input)))
        } finally {
            RhinoContext.exit()
        }
    }
}
