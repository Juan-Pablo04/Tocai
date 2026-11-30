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

public class HistoricoActivity extends AppCompatActivity {

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private boolean cliente;
    private boolean musico;
    private ApresentacaoAdapter adapter;
    private View tvVazio;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_historico);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        cliente = getIntent().getBooleanExtra("cliente", false);
        musico = getIntent().getBooleanExtra("musico", false);

        if (cliente) {
            String estabId = getIntent().getStringExtra("estabId");
            conta = estabId == null ? null : repo.buscarPorEstabId(estabId);
        } else {
            conta = repo.contaLogada();
            String tipoEsperado = musico ? Repositorio.TIPO_MUSICO : Repositorio.TIPO_DONO;
            if (conta != null && !tipoEsperado.equals(Repositorio.texto(conta, "tipo"))) {
                conta = null;
            }
        }

        //if (conta == null) {
        //    finish();
      //      return;
       // }

        tvVazio = findViewById(R.id.tvHistoricoVazio);
        adapter = new ApresentacaoAdapter(musico, repo, () -> { });
        adapter.setSomenteLeitura(true);
        adapter.setOcultarCodigo(cliente);
        ((RecyclerView) findViewById(R.id.rvHistorico)).setAdapter(adapter);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());

        carregarHistorico();
    }

    private void carregarHistorico() {
        String campo = musico ? "musicoEmail" : "donoEmail";
        String email = Repositorio.texto(conta, "email");

        renderizarEncerradas(campo, email);

        if (cliente) {
            String barUuid = getIntent().getStringExtra("estabId");
            if (barUuid == null) return;

            api.getBarHistory(barUuid).enqueue(new Callback<BarModels.ShowsListResponse>() {
                @Override
                public void onResponse(Call<BarModels.ShowsListResponse> call,
                                       Response<BarModels.ShowsListResponse> response) {
                    if (response.isSuccessful() && response.body() != null && response.body().shows != null) {
                        sincronizarShows(response.body().shows, "donoEmail", barUuid);
                        renderizarEncerradas("donoEmail", barUuid);
                    }
                }

                @Override
                public void onFailure(Call<BarModels.ShowsListResponse> call, Throwable t) {
                }
            });
            return;
        }

        if (musico) {
            api.getMyShows().enqueue(new Callback<List<BarModels.BarShow>>() {
                @Override
                public void onResponse(
                        Call<List<BarModels.BarShow>> call,
                        Response<List<BarModels.BarShow>> response
                ) {
                    if (response.isSuccessful() && response.body() != null) {
                        sincronizarShows(response.body(), campo, email);
                        renderizarEncerradas(campo, email);
                    } else if (response.code() == 401) {
                        Toast.makeText(HistoricoActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                        repo.sair(HistoricoActivity.this);
                    }
                }

                @Override
                public void onFailure(Call<List<BarModels.BarShow>> call, Throwable t) {
                    // Mantém histórico local em caso de falha de rede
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
                        sincronizarShows(response.body().shows, campo, email);
                        renderizarEncerradas(campo, email);
                    } else if (response.code() == 401) {
                        Toast.makeText(HistoricoActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                        repo.sair(HistoricoActivity.this);
                    }
                }

                @Override
                public void onFailure(Call<BarModels.ShowsListResponse> call, Throwable t) {
                    // Mantém histórico local em caso de falha de rede
                }
            });
        }
    }

    private void renderizarEncerradas(String campo, String email) {
        List<JSONObject> lista = repo.encerradas(campo, email);
        adapter.atualizar(lista);
        tvVazio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void sincronizarShows(List<BarModels.BarShow> showsApi, String campo, String emailConta) {
        List<JSONObject> locais = repo.apresentacoesPor(campo, emailConta);

        for (BarModels.BarShow s : showsApi) {
            boolean jaExiste = false;
            for (JSONObject loc : locais) {
                if (s.uuid != null && s.uuid.equals(Repositorio.texto(loc, "apiUuid"))) {
                    jaExiste = true;
                    if (s.is_finished) {
                        repo.atualizarStatus(Repositorio.texto(loc, "id"), Repositorio.STATUS_ENCERRADA);
                    }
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