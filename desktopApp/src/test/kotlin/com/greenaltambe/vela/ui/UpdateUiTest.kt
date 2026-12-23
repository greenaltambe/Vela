@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.greenaltambe.vela.ui

import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.*
import com.greenaltambe.vela.core.http.ApiClient
import com.greenaltambe.vela.core.http.HttpRequest
import com.greenaltambe.vela.core.http.HttpResponse
import com.greenaltambe.vela.core.http.HttpTransport
import com.greenaltambe.vela.core.http.InMemoryApiCache
import com.greenaltambe.vela.core.settings.InMemorySettingsStore
import com.greenaltambe.vela.core.settings.SettingsResolver
import com.greenaltambe.vela.update.AppUpdater
import com.greenaltambe.vela.update.UpdatePlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Test
import java.io.File

class UpdateUiTest {
    private val base = "https://github.com/o/r/releases/download/v2.0.0"
    private val hash = "e".repeat(64)

    private fun updater(): AppUpdater {
        val net = object : HttpTransport {
            override suspend fun execute(request: HttpRequest) = HttpResponse(
                200,
                if (request.url.endsWith("SHA256SUMS")) "$hash  Vela.apk\n"
                else """[{"tag_name":"v2.0.0","assets":[{"name":"Vela.apk","browser_download_url":"$base/Vela.apk"},{"name":"SHA256SUMS","browser_download_url":"$base/SHA256SUMS"}]}]""",
            )
        }
        val platform = object : UpdatePlatform {
            override fun fileName(version: String) = "Vela.apk"
            override suspend fun fetch(url: String, name: String, onProgress: (Long, Long?) -> Unit) = hash
            override fun keep(name: String) = "/downloads/$name"
            override fun discard(name: String) {}
            override fun open(path: String) = "Install it, then start Vela again."
        }
        return AppUpdater("1.0.0", ApiClient(net, InMemoryApiCache()), InMemorySettingsStore(), SettingsResolver(InMemorySettingsStore()), platform, CoroutineScope(Dispatchers.Unconfined), repo = "o/r")
    }

    @Test fun theStartCheckAsksOnceAndTheFileIsDownloadedFromTheDialog() = runDesktopComposeUiTest(360, 640) {
        val u = updater()
        setContent { Surface { UpdatePrompt(u) } }
        u.checkOnStart()
        waitUntil { onAllNodesWithTag("update.prompt").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Version 2.0.0 is available.").assertIsDisplayed()
        onNodeWithTag("update.download").assertIsDisplayed().performClick(); waitForIdle()
        onNodeWithTag("update.file").assertExists()
        onNodeWithTag("update.note").assertExists()
        onNodeWithTag("update.open").assertIsDisplayed()
        // The dialog is a window of its own (a second root), so [screenshot] cannot take it.
        System.getProperty("vela.screens.dir")?.let { dir ->
            Image.makeFromBitmap(onAllNodes(isRoot())[1].captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.let { File(dir, "update-prompt.png").also { f -> f.parentFile.mkdirs() }.writeBytes(it.bytes) }
        }
        onNodeWithTag("update.later").performClick(); waitForIdle()
        onNodeWithTag("update.prompt").assertDoesNotExist()
    }

    @Test fun theAboutDialogChecksOnRequest() = runDesktopComposeUiTest(360, 640) {
        val u = updater()
        setContent { Surface { UpdateCard(u) } }
        onNodeWithTag("update.check").performClick()
        waitUntil { onAllNodesWithTag("update.download").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("update.page").assertIsDisplayed()
        onNodeWithTag("update.check").assertIsEnabled()
        screenshot("popups/update-card")
        onNodeWithTag("update.download").performClick(); waitForIdle()
        onNodeWithTag("update.open").assertIsDisplayed(); onNodeWithTag("update.note").assertExists()
    }
}
