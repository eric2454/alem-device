package kz.afisha.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

/** Камерамен QR не штрихкод оқу. Рұқсатты кітапхана өзі сұрайды. */
@Composable
fun rememberScanner(onResult: (code: String, format: String) -> Unit): () -> Unit {
    val s = LocalStrings.current
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val code = result.contents
        if (!code.isNullOrBlank()) callback(code, result.formatName ?: "QR_CODE")
    }
    return {
        launcher.launch(
            ScanOptions().setPrompt(s.scanPrompt).setBeepEnabled(false).setOrientationLocked(false)
        )
    }
}

/** Телефонның дауыс тану қызметі. Мәтін қайтарады, аудионы қосымша сақтамайды. */
@Composable
fun rememberVoiceInput(onMissing: () -> Unit, onText: (String) -> Unit): () -> Unit {
    val s = LocalStrings.current
    val callback by rememberUpdatedState(onText)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { callback(it) }
    }
    return {
        val language = if (s.russian) "ru-RU" else "kk-KZ"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, s.searchHint)
        try {
            launcher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            onMissing()
        }
    }
}
