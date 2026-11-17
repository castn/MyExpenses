package org.totschnig.myexpenses.retrofit

import com.google.gson.annotations.SerializedName
import androidx.annotation.Keep
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import java.time.LocalDate
import java.time.ZonedDateTime

interface CoinApi {

    @GET("v1/exchangerate/{base}/{symbol}")
    suspend fun getExchangeRate(
        @Path("base") base: String,
        @Path("symbol") symbol: String,
        @Query("time") time: LocalDate?,
        @Header("X-CoinAPI-Key") apiKey: String
    ): ExchangeRateResult

    @Keep
    data class ExchangeRateResult(
        val time: ZonedDateTime,
        val rate: Double,
        @SerializedName("asset_id_quote") val assetIdQuote: String
    )
}
