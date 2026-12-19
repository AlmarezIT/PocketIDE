package com.pocketcode.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

/** Requests focus after the first frame; safe for dialog/sheet text fields. */
@Composable
fun rememberAutoFocus(): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) {
        withFrameNanos { }
        runCatching { requester.requestFocus() }
    }
    return requester
}

/** Case-insensitive subsequence match (used by Go to file / Search everywhere). */
fun fuzzyMatch(query: String, text: String): Boolean {
    if (query.isBlank()) return true
    var qi = 0
    for (ch in text) {
        if (ch.equals(query[qi], ignoreCase = true)) {
            qi++
            if (qi == query.length) return true
        }
    }
    return false
}
