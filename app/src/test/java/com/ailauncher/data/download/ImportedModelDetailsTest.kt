package com.ailauncher.data.download

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.ChatFormat
import com.ailauncher.domain.model.LauncherSettings
import com.ailauncher.domain.model.ModelConfig
import com.ailauncher.domain.model.ModelSpec
import com.ailauncher.domain.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * CUSTOM_MODELS (1.37): an imported file's details are read once and kept beside it as
 * `<file>.gguf.json`; a file imported before 1.37 gets them in the background; the play flavor
 * (flag off) keeps the old Qwen3-only behaviour.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ImportedModelDetailsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class Settings : SettingsRepository {
        val config = MutableStateFlow(ModelConfig())
        override val launcherSettings: Flow<LauncherSettings> = flowOf(LauncherSettings())
        override val modelConfig: Flow<ModelConfig> = config
        override suspend fun updateLauncherSettings(transform: (LauncherSettings) -> LauncherSettings) = Unit
        override suspend fun updateModelConfig(transform: (ModelConfig) -> ModelConfig) = config.update(transform)
    }

    /** A tiny GGUF header: a Llama 3 model named "Tiny Llama", Q4_K_M. */
    private fun gguf(): ByteArray {
        val out = ByteArrayOutputStream()
        fun le(size: Int, put: ByteBuffer.() -> Unit) = out.write(ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(put).array())
        fun str(s: String) {
            val bytes = s.toByteArray()
            le(8) { putLong(bytes.size.toLong()) }
            out.write(bytes)
        }
        out.write("GGUF".toByteArray())
        le(4) { putInt(3) }
        le(8) { putLong(1) } // tensors
        le(8) { putLong(4) } // keys
        fun text(key: String, value: String) {
            str(key)
            le(4) { putInt(8) }
            str(value)
        }
        text("general.architecture", "llama")
        text("general.name", "Tiny Llama")
        str("general.file_type")
        le(4) { putInt(4) }
        le(4) { putInt(15) }
        text("tokenizer.chat_template", "<|start_header_id|>{{ role }}<|end_header_id|>")
        str("token_embd.weight")
        le(4) { putInt(2) }
        le(8) { putLong(64) }
        le(8) { putLong(1000) }
        le(4) { putInt(12) }
        le(8) { putLong(0) }
        out.write(ByteArray(256))
        return out.toByteArray()
    }

    @Test
    fun detailsAreReadOnceAndKeptBesideTheFile() = runBlocking {
        val workManager = try {
            WorkManager.initialize(context, Configuration.Builder().setExecutor(Executors.newSingleThreadExecutor()).build())
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            WorkManager.getInstance(context)
        }
        val dir = File(ModelDownloadWorker.modelsDir(context), "imported").apply { mkdirs() }
        val model = File(dir, "tiny.gguf").apply { writeBytes(gguf()) }
        val saved = File(dir, "tiny.gguf.json")
        val id = ModelSpec.IMPORTED_PREFIX + "tiny.gguf"
        val settings = Settings()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val repository = ModelRepositoryImpl(context, workManager, settings, scope)
            val option = repository.options.first().single { it.spec.id == id }.spec
            if (!BuildConfig.CUSTOM_MODELS) {
                assertThat(option.chatFormat).isEqualTo(ChatFormat.QWEN3)
                assertThat(option.displayName).isEqualTo("tiny")
                assertThat(saved.exists()).isFalse()
                return@runBlocking
            }
            assertThat(option.chatFormat).isEqualTo(ChatFormat.LLAMA3)
            assertThat(option.displayName).isEqualTo("Tiny Llama · Q4_K_M")
            assertThat(option.summary).isEqualTo("Llama 3 format · 64K · Q4_K_M · phone actions limited")
            assertThat(option.details?.parameters).isEqualTo(64_000)
            assertThat(saved.readText()).contains("\"architecture\":\"llama\"")

            repository.select(id)
            assertThat(repository.spec.chatFormat).isEqualTo(ChatFormat.LLAMA3)

            // Imported before 1.37 (no details file): Qwen3 at first, then read in the background.
            saved.delete()
            val fresh = ModelRepositoryImpl(context, workManager, settings, scope)
            var waited = 0
            while ((fresh.spec.id != id || fresh.spec.chatFormat != ChatFormat.LLAMA3) && waited < 100) {
                Thread.sleep(50)
                waited++
            }
            assertThat(fresh.spec.chatFormat).isEqualTo(ChatFormat.LLAMA3)
            assertThat(saved.exists()).isTrue()

            fresh.delete(id)
            assertThat(model.exists()).isFalse()
            assertThat(saved.exists()).isFalse()
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }
}
