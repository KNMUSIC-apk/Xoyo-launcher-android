package com.movtery.zalithlauncher.ai.actions

import org.junit.Assert.assertEquals
import org.junit.Test

class ModInstallIntentTest {
    @Test fun recognizesExplicitRequests() {
        assertEquals(ModInstallIntent.Result.Search("Sodium"), ModInstallIntent.parse("Cài mod Sodium cho tôi"))
        assertEquals(ModInstallIntent.Result.Search("lithium"), ModInstallIntent.parse("hãy cài lithium nhé"))
        assertEquals(ModInstallIntent.Result.Search("sodium"), ModInstallIntent.parse("install mod sodium please"))
    }
    @Test fun emptyRequestAsksForAName() {
        assertEquals(ModInstallIntent.Result.AskName, ModInstallIntent.parse("cài mod"))
        assertEquals(ModInstallIntent.Result.AskName, ModInstallIntent.parse("cài mod cho tôi"))
    }
    @Test fun questionsAndLongTextDoNotStartSearch() {
        assertEquals(ModInstallIntent.Result.NotInstall, ModInstallIntent.parse("Cách cài mod Sodium?"))
        assertEquals(ModInstallIntent.Result.NotInstall, ModInstallIntent.parse("Tại sao cài mod lỗi?"))
        assertEquals(ModInstallIntent.Result.NotInstall, ModInstallIntent.parse("cài " + "a".repeat(151)))
        assertEquals(ModInstallIntent.Result.NotInstall, ModInstallIntent.parse("giúp mình hiểu Sodium"))
    }
    @Test fun doesNotTruncateNamesStartingWithMod() {
        assertEquals(ModInstallIntent.Result.Search("modernfix"), ModInstallIntent.parse("cài modernfix"))
    }
}
