package com.example.zenith

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

// ─────────────────────────────────────────────────────────────────────────────
// ZenithApplication — the Application class
//
// @HiltAndroidApp triggers Hilt's code generation and sets up the
// dependency injection container for the whole app.
//
// Without this, Hilt doesn't work at all — it's the root of the DI tree.
//
// You also need to register this in AndroidManifest.xml (see below).
// ─────────────────────────────────────────────────────────────────────────────

@HiltAndroidApp
class ZenithApplication : Application()