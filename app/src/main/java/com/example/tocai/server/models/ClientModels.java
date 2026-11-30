package com.example.tocai.server.models;

import java.util.List;

public class ClientModels {

    // =========================================================================
    // ENTIDADES E RESPOSTAS DO DASHBOARD DO BAR
    // =========================================================================

    public static class Client {
        public String uuid;
        public String name;
        public String cpf;
        public String email;
    }

    public static class ClientAuthResponse {
        public String message;
        public Client client;
        public String token;
    }

    public static class ActiveShow {
        public String uuid;
        public boolean is_finished;
        public String bar_uuid;
        public String singer_uuid;
        public String singer_name;
        public String singer_email;
        public String date;
        public String mode;
        public int hype_limit;
        public String code;
    }

    public static class SongQueueItem {
        public String uuid;
        public String requester_id;
        public String title;
        public String artist;
        public int hype_count;
        public boolean user_hyped;
    }

    public static class BarDashboardResponse {
        public BarModels.Bar bar;
        public ActiveShow activeShow;
        public List<SingerModels.RepertoireSong> repertoire;
        public List<SongQueueItem> queue;
        public int usedHypes;
    }

    // =========================================================================
    // REQUESTS E RESPONSES DE AÇÕES DO CLIENTE
    // =========================================================================

    public static class RegisterClientRequest {
        public String name;
        public String cpf;
        public String email;
        public String password;

        public RegisterClientRequest(String name, String cpf, String email, String password) {
            this.name = name;
            this.cpf = cpf;
            this.email = email;
            this.password = password;
        }
    }

    public static class UpdateClientRequest {
        public String name;

        public UpdateClientRequest(String name) {
            this.name = name;
        }
    }

    public static class VerifyPresenceRequest {
        public String code;
        public Double latitude;
        public Double longitude;

        public static VerifyPresenceRequest byCode(String code) {
            VerifyPresenceRequest req = new VerifyPresenceRequest();
            req.code = code;
            return req;
        }

        public static VerifyPresenceRequest byLocation(double latitude, double longitude) {
            VerifyPresenceRequest req = new VerifyPresenceRequest();
            req.latitude = latitude;
            req.longitude = longitude;
            return req;
        }
    }

    public static class VerifyPresenceResponse {
        public boolean confirmed;
        public String method;
        public Integer distanceMeters;
    }

    public static class SongRequestBody {
        public String requesterId;
        public String title;
        public String artist;

        public SongRequestBody(String requesterId, String title, String artist) {
            this.requesterId = requesterId;
            this.title = title;
            this.artist = artist;
        }
    }
}