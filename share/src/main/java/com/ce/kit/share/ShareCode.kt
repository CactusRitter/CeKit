package com.ce.kit.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.os.PersistableBundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ce.kit.ui.AccentButton
import com.ce.kit.ui.CeRadius
import com.ce.kit.ui.GlassTextField
import com.ce.kit.ui.SoftButton
import com.ce.kit.ui.settings.SettingsCard
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** "Scan the code" and "Paste the code": the way in on the device that joins. [wrong]: the last one was not a code of this app. */
@Composable
fun JoinCard(title: String, body: String, enabled: Boolean, wrong: Boolean, onCode: (String) -> Unit) {
    val context = LocalContext.current
    var typing by rememberSaveable { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    SettingsCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (wrong) Text(stringResource(R.string.kit_share_wrong), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        if (typing) GlassTextField(typed, { typed = it }, label = stringResource(R.string.kit_share_code), singleLine = true)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (typing) AccentButton(stringResource(R.string.kit_share_connect), { onCode(typed) }, enabled = typed.isNotBlank() && enabled)
            else {
                // Without Google's scanner, the code can still be pasted.
                AccentButton(stringResource(R.string.kit_share_scan), { scan(context, onCode) { typing = true } }, enabled = enabled)
                SoftButton(stringResource(R.string.kit_share_paste), { typing = true })
            }
        }
    }
}

/** The [code] another device scans to join, with a way to copy it. */
@Composable
fun CodeCard(code: String, how: String, onHide: () -> Unit) {
    val context = LocalContext.current
    SettingsCard {
        Text(stringResource(R.string.kit_share_scan_this), style = MaterialTheme.typography.titleMedium)
        Text(how, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val drawn = remember(code) { qr(code).asImageBitmap() }
            // Black on white whatever the theme: that is what cameras read best.
            Image(drawn, stringResource(R.string.kit_share_code), Modifier.background(Color.White, RoundedCornerShape(CeRadius.panel)).padding(18.dp).size(230.dp), filterQuality = FilterQuality.None)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(stringResource(R.string.kit_share_copy), { copySecret(context, code) })
                SoftButton(stringResource(R.string.kit_share_hide), onHide)
            }
        }
    }
}

private fun scan(context: Context, onCode: (String) -> Unit, unavailable: () -> Unit) {
    val only = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    GmsBarcodeScanning.getClient(context, only).startScan().addOnSuccessListener { onCode(it.rawValue.orEmpty()) }.addOnFailureListener { unavailable() }
}

/** Marked so that the phone does not show it on the screen when it is copied. */
private fun copySecret(context: Context, code: String) {
    val clip = ClipData.newPlainText(context.applicationInfo.loadLabel(context.packageManager), code)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

/** One dot for each square; it is made bigger when it is drawn. */
private fun qr(text: String): Bitmap {
    val squares = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
    val dots = IntArray(squares.width * squares.height) { if (squares[it % squares.width, it / squares.width]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(dots, squares.width, squares.height, Bitmap.Config.ARGB_8888)
}
