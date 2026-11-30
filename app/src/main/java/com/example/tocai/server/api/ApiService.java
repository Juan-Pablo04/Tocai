package com.example.tocai.server.api;

import com.example.tocai.server.models.BarModels;
import com.example.tocai.server.models.ClientModels;
import com.example.tocai.server.models.SingerModels;

import java.util.List;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ApiService {

    ////////////////// AUTH ////////////////////////////////
    @POST("auth/login")
    Call<BarModels.UnifiedAuthResponse> login(@Body SingerModels.LoginRequest request);
    ////////////////// BAR ////////////////////////////////////
     @POST("bar/register")
     Call<BarModels.BarLoginResponse> registerBar(@Body BarModels.RegisterBarRequest request);

    @POST("bar/login")
    Call<BarModels.BarLoginResponse> loginBar(@Body BarModels.LoginBarRequest body);

    @POST("bar/register-show")
    Call<BarModels.RegisterShowResponse> registerShow(@Body BarModels.RegisterShowRequest body);

    @GET("bar/show/{uuid}")
    Call<BarModels.ShowResponse> getShow(@Path("uuid") String uuid);

    @GET("bar/shows")
    Call<BarModels.ShowsListResponse> getShows(
            @Query("singerUuid") String singerUuid,
            @Query("date") String date
    );
    @GET("bar/me")
    Call<BarModels.BarProfileResponse> getMyBar();

    @PATCH("bar/me")
    Call<BarModels.BarProfileResponse> updateMyBar(@Body BarModels.UpdateBarRequest body);
    @PATCH("bar/show/{uuid}/status")
    Call<BarModels.ShowResponse> updateShowStatus(
            @Path("uuid") String uuid,
            @Body BarModels.UpdateShowStatusRequest body
    );

    ///SINGER

    @GET("singer/me/repertoire")
    Call<SingerModels.RepertoireListResponse> getMyRepertoire();

    @POST("singer/me/repertoire")
    Call<SingerModels.AddRepertoireSongResponse> addMyRepertoireSong(
            @Body SingerModels.AddRepertoireSongRequest body
    );
    @PATCH("singer/me")
    Call<SingerModels.SingerProfileResponse> updateMyProfile(
            @Body SingerModels.UpdateSingerRequest body
    );

    @DELETE("singer/me/repertoire/{songUuid}")
    Call<BarModels.MessageResponse> removeMyRepertoireSong(@Path("songUuid") String songUuid);
    @POST("singer/register")
    Call<SingerModels.AuthResponse> registerSinger(@Body SingerModels.RegisterSingerRequest request);
    /// OLD @POST("singer/register")
   /// Call<SingerModels.RegisterResponse> registerSinger(@Body SingerModels.RegisterSingerRequest body);
    @POST("singer/login")
    Call<SingerModels.AuthResponse> loginSinger(@Body SingerModels.LoginRequest body);

    @GET("singer/me")
    Call<SingerModels.Singer> getMyProfile();


    @GET("singer/me/shows")
    Call<List<BarModels.BarShow>> getMyShows();
    @GET("singer/{uuid}")
    Call<SingerModels.Singer> getSingerByUuid(@Path("uuid") String uuid);

    @GET("singer")
    Call<SingerModels.SingersListResponse> listSingers();

    // =========================================================================
    // CLIENT
    // =========================================================================

    @POST("client/register")
    Call<ClientModels.ClientAuthResponse> registerClient(@Body ClientModels.RegisterClientRequest request);

    @PATCH("client/me")
    Call<ClientModels.ClientAuthResponse> updateMyClientProfile(@Body ClientModels.UpdateClientRequest body);

    @GET("client/bar/{barUuid}/dashboard")
    Call<ClientModels.BarDashboardResponse> getBarDashboard(
            @Path("barUuid") String barUuid,
            @Query("requesterId") String requesterId
    );

    @GET("client/bar/{barUuid}/history")
    Call<BarModels.ShowsListResponse> getBarHistory(@Path("barUuid") String barUuid);

    @POST("client/bar/{barUuid}/verify-presence")
    Call<ClientModels.VerifyPresenceResponse> verifyPresence(
            @Path("barUuid") String barUuid,
            @Body ClientModels.VerifyPresenceRequest body
    );

    @POST("client/show/{showUuid}/requests")
    Call<BarModels.MessageResponse> addSongRequest(
            @Path("showUuid") String showUuid,
            @Body ClientModels.SongRequestBody body
    );

    @DELETE("client/show/{showUuid}/requests/{requestUuid}")
    Call<BarModels.MessageResponse> cancelSongRequest(
            @Path("showUuid") String showUuid,
            @Path("requestUuid") String requestUuid,
            @Query("requesterId") String requesterId
    );

    @POST("client/show/{showUuid}/requests/{requestUuid}/hype")
    Call<BarModels.MessageResponse> hypeSongRequest(
            @Path("showUuid") String showUuid,
            @Path("requestUuid") String requestUuid
    );
}
