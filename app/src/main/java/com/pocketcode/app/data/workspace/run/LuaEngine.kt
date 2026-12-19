package com.pocketcode.app.data.workspace.run

import android.content.Context

/**
 * Lua engine — LuaJ (pure JVM) or Lua 5.4 native.
 *
 * Requires LuaJ dependency or NDK cross-compile of Lua 5.4 with JNI wrapper.
 * Until added, this is a stub.
 */
class LuaEngine(private val context: Context) : UnavailableEngine(
    EngineId.LUA,
    "Lua not available — LuaJ or Lua 5.4 native binary not built. " +
        "Add LuaJ dependency or NDK build in a later spike.",
    extensions = listOf("lua"),
)
