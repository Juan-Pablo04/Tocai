package com.example.tocai.server.models;

import java.util.List;

public class SingerModels {


    public static class SingersListResponse {
        public List<Singer> singers;
    }

    public static class RegisterResponse {
        public String message;
        public Singer singer;
    }

    public static class RegisterSingerRequest {
        public String name;
        public String cpf;
        public String desc;
        public String email;
        public String password;

        public RegisterSingerRequest(String name, String cpf, String desc, String email, String password) {
            this.name = name;
            this.cpf = cpf;
            this.desc = desc;
            this.email = email;
            this.password = password;
        }
    }

    public static class LoginRequest {
        public String email;
        public String password;

        public LoginRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static class Singer {
        public String uuid;
        public String name;
        public String cpf;
        public String desc;
        public String genres;
        public String email;
    }

    public static class AuthResponse {
        public Singer singer;
        public String token;
    }

    public static class BarShow {
        public String uuid;
        public boolean is_finished;
        public String bar_uuid;
        public String singer_uuid;
        public String date;
        public String mode;
        public String hype_limit;
        public String bar_name;
        public String bar_address;
    }

    public static class RepertoireSong {
        public String uuid;
        public String title;
        public String artist;
    }

    public static class RepertoireListResponse {
        public List<RepertoireSong> songs;
    }

    public static class AddRepertoireSongRequest {
        public String title;
        public String artist;

        public AddRepertoireSongRequest(String title, String artist) {
            this.title = title;
            this.artist = artist;
        }
    }

    public static class AddRepertoireSongResponse {
        public RepertoireSong song;
    }

    public static class UpdateSingerRequest {
        public String name;
        public String desc;
        public String genres;

        public UpdateSingerRequest(String name, String desc, String genres) {
            this.name = name;
            this.desc = desc;
            this.genres = genres;
        }
    }

    public static class SingerProfileResponse {
        public String message;
        public Singer singer;
    }
}