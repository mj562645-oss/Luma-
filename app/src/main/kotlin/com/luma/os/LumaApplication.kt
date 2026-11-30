package com.luma.os

import android.app.Application

/**
 * Application entry point.
 *
 * Deliberately tiny: it initialises the composition root and nothing else. There is no
 * background work started here, no wakelock, no analytics initialisation and no network
 * call — Luma OS does no continuous background processing while idle.
 */
class LumaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        LumaGraph.init(this)
    }
}
