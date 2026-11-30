package com.example.tocai;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;


import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProximasActivity extends AppCompatActivity {

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private boolean musico;
    private ApresentacaoAdapter adapter;
    private View vazio;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_historico);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        musico = getIntent().getBooleanExtra("musico", false);

        conta = repo.contaLogada();
        String tipoEsperado = musico ? Repositorio.TIPO_MUSICO : Repositorio.TIPO_DONO;
        if (conta == null || !tipoEsperado.equals(Repositorio.texto(conta, "tipo"))) {
            repo.sair(this);
            return;
        }

        ((TextView) findViewById(R.id.tvTituloTela)).setText("Próximas apresentações");
        ((TextView) findViewById(R.id.tvHistoricoVazio)).setText("Nenhuma próxima apresentação.");
        vazio = findViewById(R.id.tvHistoricoVazio);

        adapter = new ApresentacaoAdapter(musico, repo, this::carregar);
        ((RecyclerView) findViewById(R.id.rvHistorico)).setAdapter(adapter);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        carregar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) carregar();
    }

    private void carregar() {
        String campo = musico ? "musicoEmail" : "donoEmail";
        String email = Repositorio.texto(conta, "email");

        renderizarLocal(campo, email);

        if (musico) {
            api.getMyShows().enqueue(new Callback<List<BarModels.BarShow>>() {
                @Override
                public void onResponse(
                        Call<List<BarModels.BarShow>> call,
                        Response<List<BarModels.BarShow>> response
                ) {
                    if (response.isSuccessful() && response.body() != null) {
                        sincronizarShows(response.body());
                        renderizarLocal(campo, email);
                    } else if (response.code() == 401) {
                        Toast.makeText(ProximasActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                        repo.sair(ProximasActivity.this);
                    }
                }

                @Override
                public void onFailure(Call<List<BarModels.BarShow>> call, Throwable t) {
                    // Mantém dados locais em caso de falha de rede
                }
            });
        } else {
            api.getShows(null, null).enqueue(new Callback<BarModels.ShowsListResponse>() {
                @Override
                public void onResponse(
                        Call<BarModels.ShowsListResponse> call,
                        Response<BarModels.ShowsListResponse> response
                ) {
                    if (response.isSuccessful() && response.body() != null && response.body().shows != null) {
                        sincronizarShows(response.body().shows);
                        renderizarLocal(campo, email);
                    } else if (response.code() == 401) {
                        Toast.makeText(ProximasActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                        repo.sair(ProximasActivity.this);
                    }
                }

                @Override
                public void onFailure(Call<BarModels.ShowsListResponse> call, Throwable t) {
                    // Mantém dados locais em caso de falha de rede
                }
            });
        }
    }

    private void renderizarLocal(String campo, String email) {
        List<JSONObject> lista = repo.proximas(campo, email);
        adapter.atualizar(lista);
        vazio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void sincronizarShows(List<BarModels.BarShow> showsApi) {
        String emailConta = Repositorio.texto(conta, "email");
        String campo = musico ? "musicoEmail" : "donoEmail";
        List<JSONObject> locais = repo.apresentacoesPor(campo, emailConta);

        for (BarModels.BarShow s : showsApi) {
            boolean jaExiste = false;
            for (JSONObject loc : locais) {
                if (s.uuid != null && s.uuid.equals(Repositorio.texto(loc, "apiUuid"))) {
                    jaExiste = true;
                    break;
                }
            }
            if (!jaExiste) {
                JSONObject obj = new JSONObject();
                try {
                    obj.put("apiUuid", s.uuid);
                    obj.put("donoEmail", musico ? "" : emailConta);
                    obj.put("estabelecimento", Repositorio.texto(conta, "estabelecimento"));
                    obj.put("musicoEmail", musico ? emailConta : (s.email != null ? s.email : ""));
                    obj.put("musicoNome", s.singer_uuid != null ? s.singer_uuid : "");
                    obj.put("data", s.date != null ? s.date : "");
                    obj.put("modo", s.mode != null ? s.mode : "livre");
                    obj.put("hypes", parseHypes(s.hype_limit));
                    obj.put("codigo", s.code != null ? s.code : "");
                } catch (JSONException ignored) {
                }
                repo.adicionarApresentacao(obj);
                if (s.is_finished) {
                    repo.atualizarStatus(Repositorio.texto(obj, "id"), Repositorio.STATUS_ENCERRADA);
                }
            }
        }
    }

    private int parseHypes(String limite) {
        if (limite == null || limite.trim().isEmpty()) return 2;
        try {
            return Integer.parseInt(limite.trim());
        } catch (NumberFormatException e) {
            return 2;
        }
    }
}