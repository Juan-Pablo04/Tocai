package com.example.tocai.server.models;

import java.util.List;

public class BarModels {

    // --- Requests ---

    public static class UnifiedAuthResponse {
        public String role; // "bar", "singer" ou "client"
        public String token;
        public BarModels.Bar bar;
        public SingerModels.Singer singer;
        public ClientModels.Client client;
    }
    public static class RegisterBarRequest {
        public String name;
        public String owner;
        public String cnpj;
        public String address;
        public double latitude;
        public double longitude;
        public String password;
        public String email;

        public RegisterBarRequest(
                String name,
                String owner,
                String cnpj,
                String address,
                double latitude,
                double longitude,
                String password,
                String email
        ) {
            this.name = name;
            this.owner = owner;
            this.cnpj = cnpj;
            this.address = address;
            this.latitude = latitude;
            this.longitude = longitude;
            this.password = password;
            this.email = email;
        }
    }

    public static class LoginBarRequest {
        public String email;
        public String password;

        public LoginBarRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static class RegisterShowRequest {
        public String singer_uuid;
        public String date;
        public String mode;
        public String hype_limit;
        public String email;
        public String code;

        public RegisterShowRequest(
                String singer_uuid,
                String date,
                String mode,
                String hype_limit,
                String email,
                String code
        ) {
            this.singer_uuid = singer_uuid;
            this.date = date;
            this.mode = mode;
            this.hype_limit = hype_limit;
            this.email = email;
            this.code = code;
        }
    }

    // --- Entidades ---

    public static class Bar {
        public String uuid;
        public String owner;
        public String name;
        public String cnpj;
        public String address;
        public String email;
        public Double latitude;
        public Double longitude;
    }

    public static class BarShow {
        public String uuid;
        public boolean is_finished;
        public String bar_uuid;
        public String singer_uuid;
        public String date;
        public String mode;
        public String hype_limit;
        public String email;
        public String code;
        public String bar_name;
        public String bar_address;
    }

    // --- Responses ---

    public static class MessageResponse {
        public String message;
    }

    public static class RegisterShowResponse {
        public String message;
        public BarShow show;
    }

    public static class ShowResponse {
        public BarShow show;
    }

    public static class ShowsListResponse {
        public List<BarShow> shows;
    }

    // Ajuste os campos conforme o retorno exato do seu authService.loginBar(...)
    public static class BarLoginResponse {
        public String token;
        public Bar bar;
    }
    public static class BarProfileResponse {
        public Bar bar;
    }

    public static class UpdateBarRequest {
        public String name;
        public String cnpj;
        public String address;

        public UpdateBarRequest(String name, String cnpj, String address) {
            this.name = name;
            this.cnpj = cnpj;
            this.address = address;
        }
    }
    public static class UpdateShowStatusRequest {
        public boolean is_finished;

        public UpdateShowStatusRequest(boolean is_finished) {
            this.is_finished = is_finished;
        }
    }
}