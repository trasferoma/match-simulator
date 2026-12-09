package org.tasktelemetry.matchsimulator.android.match

val noQuickMatch = QuickMatchGame { _, _, _, _, _, _, _ -> error("the quick match is not played in this test") }
