package com.example.tocai;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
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

public class MusicoAgendaActivity extends AppCompatActivity {

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private ApresentacaoAdapter adapter;
    private TextView tvVazia;
    private Button btnProximas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_musico1);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        conta = repo.contaLogada();
        if (conta == null) {
            repo.sair(this);
            return;
        }

        tvVazia = findViewById(R.id.tvListaVazia);
        btnProximas = findViewById(R.id.btnProximasMusico);
        RecyclerView rv = findViewById(R.id.rvAgenda);
        adapter = new ApresentacaoAdapter(true, repo, this::carregarLista);
        rv.setAdapter(adapter);

        findViewById(R.id.btnHistoricoMusico).setOnClickListener(v -> {
            Intent intent = new Intent(this, HistoricoActivity.class);
            intent.putExtra("musico", true);
            startActivity(intent);
        });
        btnProximas.setOnClickListener(v -> {
            Intent intent = new Intent(this, ProximasActivity.class);
            intent.putExtra("musico", true);
            startActivity(intent);
        });
        findViewById(R.id.btnPerfil).setOnClickListener(v ->
                Repositorio.ir(this, MusicoPerfilActivity.class));

        carregarLista();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) carregarLista();
    }

    private void carregarLista() {
        String email = Repositorio.texto(conta, "email");
        renderizarListasLocais(email);

        api.getMyShows().enqueue(new Callback<List<BarModels.BarShow>>() {
            @Override
            public void onResponse(
                    Call<List<BarModels.BarShow>> call,
                    Response<List<BarModels.BarShow>> response
            ) {
                if (response.isSuccessful() && response.body() != null) {
                    sincronizarShowsNaBaseLocal(email, response.body());
                    renderizarListasLocais(email);
                } else if (response.code() == 401) {
                    Toast.makeText(MusicoAgendaActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                    repo.sair(MusicoAgendaActivity.this);
                }
            }

            @Override
            public void onFailure(Call<List<BarModels.BarShow>> call, Throwable t) {
                // Mantém dados locais se a API estiver indisponível
            }
        });
    }

    private void renderizarListasLocais(String email) {
        List<JSONObject> lista = repo.destaque("musicoEmail", email);
        adapter.atualizar(lista);
        tvVazia.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);

        int proximas = repo.proximas("musicoEmail", email).size();
        btnProximas.setVisibility(proximas > 0 ? View.VISIBLE : View.GONE);
        btnProximas.setText("Ver próximas apresentações (" + proximas + ")");
    }

    private void sincronizarShowsNaBaseLocal(String musicoEmail, List<BarModels.BarShow> showsApi) {
        List<JSONObject> locais = repo.apresentacoesPor("musicoEmail", musicoEmail);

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
                    obj.put("donoEmail", "");
                    obj.put("estabelecimento", s.bar_name != null && !s.bar_name.isEmpty()
                            ? s.bar_name
                            : (s.bar_uuid != null ? s.bar_uuid : ""));
                    obj.put("musicoEmail", musicoEmail);
                    obj.put("musicoNome", Repositorio.texto(conta, "nome"));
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