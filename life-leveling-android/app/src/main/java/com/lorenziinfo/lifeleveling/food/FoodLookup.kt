package com.lorenziinfo.lifeleveling.food

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Código de barras dos alimentos:
 *  - leitura pelo leitor do Google Play Services (o app não precisa de permissão de câmera);
 *  - dados nutricionais do Open Food Facts (base aberta e gratuita).
 */
object FoodLookup {

    data class Product(
        val code: String,
        val name: String,
        val kcalPer100: Double,
        val proteinPer100: Double,
        val servingGrams: Double?
    )

    fun scan(context: Context, onCode: (String) -> Unit, onError: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { b -> b.rawValue?.let(onCode) ?: onError("Não consegui ler o código.") }
            .addOnFailureListener { onError("O leitor não abriu. Verifique se o Google Play Services está atualizado.") }
    }

    suspend fun lookup(code: String): Product? = withContext(Dispatchers.IO) {
        runCatching {
            val clean = code.filter { it.isDigit() }
            if (clean.isEmpty()) return@runCatching null
            val url = URL("https://world.openfoodfacts.org/api/v2/product/$clean.json?fields=product_name,product_name_pt,brands,nutriments,serving_quantity")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("User-Agent", "LifeLeveling-Android/1.0 (app pessoal)")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val root = Json.parseToJsonElement(body).jsonObject
            if (root["status"]?.jsonPrimitive?.intOrNull != 1) return@runCatching null
            val p = root["product"]?.jsonObject ?: return@runCatching null
            val n = p["nutriments"] as? JsonObject
            fun num(key: String) = n?.get(key)?.jsonPrimitive?.doubleOrNull
            val kcal = num("energy-kcal_100g") ?: num("energy_100g")?.let { it / 4.184 } ?: return@runCatching null
            val name = listOf("product_name_pt", "product_name").firstNotNullOfOrNull { k ->
                p[k]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            } ?: "Produto $clean"
            val brand = p["brands"]?.jsonPrimitive?.content?.split(",")?.firstOrNull()?.trim().orEmpty()
            Product(
                code = clean,
                name = if (brand.isNotBlank() && !name.contains(brand, true)) "$name ($brand)" else name,
                kcalPer100 = kcal,
                proteinPer100 = num("proteins_100g") ?: 0.0,
                servingGrams = p["serving_quantity"]?.jsonPrimitive?.doubleOrNull
            )
        }.getOrNull()
    }
}
