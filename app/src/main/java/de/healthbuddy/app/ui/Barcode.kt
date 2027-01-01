package de.healthbuddy.app.ui

import android.content.Context
import android.widget.Toast
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Barcode oder QR-Code aus dem Kochbuch scannen mit dem Scanner von Google Play-Diensten: eigene Kamera-Ansicht,
 * die App braucht dafür keine Kamera-Berechtigung.
 */
fun startBarcodeScan(context: Context, onCode: (String) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E, Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { b -> b.rawValue?.takeIf { it.isNotBlank() }?.let(onCode) }
        .addOnFailureListener { e -> Toast.makeText(context, "Scanner nicht verfügbar: ${e.message}", Toast.LENGTH_LONG).show() }
}
