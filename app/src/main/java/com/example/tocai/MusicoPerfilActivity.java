package com.example.tocai;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.SingerModels;

import org.json.JSONException;
import org.json.JSONObject;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MusicoPerfilActivity extends AppCompatActivity {

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private EditText edtNomeArtistico, edtGeneros, edtDescricao;
    private TextView tvNomeArtistico, tvTipoNota;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_musico2);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        conta = repo.contaLogada();
        if (conta == null) {
            repo.sair(this);
            return;
        }

        edtNomeArtistico = findViewById(R.id.edtNomeArtistico);
        edtGeneros = findViewById(R.id.edtGeneros);
        edtDescricao = findViewById(R.id.edtDescricao);
        tvNomeArtistico = findViewById(R.id.tvNomeArtistico);
        tvTipoNota = findViewById(R.id.tvTipoNota);

        preencherComCacheLocal();

        findViewById(R.id.btnSalvarPerfil).setOnClickListener(v -> salvar());
        findViewById(R.id.btnRepertorio).setOnClickListener(v ->
                startActivity(new Intent(this, MusicoRepertorioActivity.class)));
        findViewById(R.id.btnSair).setOnClickListener(v -> repo.sair(this));
        findViewById(R.id.btnSairApp).setOnClickListener(v -> finishAffinity());
        findViewById(R.id.btnAgenda).setOnClickListener(v ->
                Repositorio.ir(this, MusicoAgendaActivity.class));

        carregarPerfilDaApi();
    }

    private void preencherComCacheLocal() {
        String nome = Repositorio.texto(conta, "nome");
        String generos = Repositorio.texto(conta, "generos");
        String descricao = Repositorio.texto(conta, "descricao");
        if (descricao.isEmpty()) {
            descricao = Repositorio.texto(conta, "desc");
        }

        edtNomeArtistico.setText(nome);
        edtGeneros.setText(generos);
        edtDescricao.setText(descricao);
        atualizarCabecalho(nome);
    }

    private void carregarPerfilDaApi() {
        api.getMyProfile().enqueue(new Callback<SingerModels.Singer>() {
            @Override
            public void onResponse(
                    Call<SingerModels.Singer> call,
                    Response<SingerModels.Singer> response
            ) {
                if (response.isSuccessful() && response.body() != null) {
                    SingerModels.Singer singer = response.body();

                    String nome = singer.name != null ? singer.name : "";
                    String generos = singer.genres != null && !singer.genres.isEmpty()
                            ? singer.genres
                            : Repositorio.texto(conta, "generos");
                    String descricao = singer.desc != null ? singer.desc : "";

                    edtNomeArtistico.setText(nome);
                    edtGeneros.setText(generos);
                    edtDescricao.setText(descricao);
                    atualizarCabecalho(nome);

                    sincronizarContaLocal(nome, generos, descricao, singer.uuid);
                } else if (response.code() == 401) {
                    Toast.makeText(MusicoPerfilActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                    repo.sair(MusicoPerfilActivity.this);
                }
            }

            @Override
            public void onFailure(Call<SingerModels.Singer> call, Throwable t) {
                // Mantém dados locais exibidos caso a API esteja indisponível
            }
        });
    }

    private void atualizarCabecalho(String nome) {
        tvNomeArtistico.setText(nome);
        tvTipoNota.setText("Músico · ★ sem notas");
    }

    private void sincronizarContaLocal(String nome, String generos, String descricao, String uuid) {
        try {
            conta.put("nome", nome);
            conta.put("generos", generos);
            conta.put("descricao", descricao);
            conta.put("desc", descricao);
            if (uuid != null && !uuid.isEmpty()) {
                conta.put("apiUuid", uuid);
            }
            repo.atualizarConta(conta);
        } catch (JSONException ignored) {
        }
    }

    private void salvar() {
        String nome = edtNomeArtistico.getText().toString().trim();
        String generos = edtGeneros.getText().toString().trim();
        String descricao = edtDescricao.getText().toString().trim();

        if (nome.isEmpty()) {
            edtNomeArtistico.setError("Informe o nome artístico");
            edtNomeArtistico.requestFocus();
            return;
        }

        SingerModels.UpdateSingerRequest req =
                new SingerModels.UpdateSingerRequest(nome, descricao, generos);

        api.updateMyProfile(req).enqueue(new Callback<SingerModels.SingerProfileResponse>() {
            @Override
            public void onResponse(
                    Call<SingerModels.SingerProfileResponse> call,
                    Response<SingerModels.SingerProfileResponse> response
            ) {
                if (response.isSuccessful() && response.body() != null) {
                    SingerModels.Singer atualizado = response.body().singer;
                    String nomeFinal = (atualizado != null && atualizado.name != null)
                            ? atualizado.name
                            : nome;
                    String generosFinal = (atualizado != null && atualizado.genres != null)
                            ? atualizado.genres
                            : generos;
                    String descFinal = (atualizado != null && atualizado.desc != null)
                            ? atualizado.desc
                            : descricao;

                    sincronizarContaLocal(
                            nomeFinal,
                            generosFinal,
                            descFinal,
                            atualizado != null ? atualizado.uuid : null
                    );
                    atualizarCabecalho(nomeFinal);
                    Toast.makeText(MusicoPerfilActivity.this, "Perfil salvo na API", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MusicoPerfilActivity.this, "Erro ao salvar (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<SingerModels.SingerProfileResponse> call, Throwable t) {
                Toast.makeText(MusicoPerfilActivity.this, "Falha de rede ao salvar: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}