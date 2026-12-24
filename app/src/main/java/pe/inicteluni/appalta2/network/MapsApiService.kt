package pe.inicteluni.appalta2.network

import pe.inicteluni.appalta2.data.models.NdviSummaryResponse
import pe.inicteluni.appalta2.data.models.TileJsonResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface MapsApiService {

    @GET("v1/maps/{storageId}/rgb/tilejson")
    suspend fun getRgbTileJson(
        @Path("storageId") storageId: String
    ): Response<TileJsonResponse>

    @GET("v1/maps/{storageId}/trees/ndvi/summary")
    suspend fun getTreesNdviSummary(
        @Path("storageId") storageId: String
    ): Response<NdviSummaryResponse>
}
