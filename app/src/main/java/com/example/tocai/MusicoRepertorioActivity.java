package com.example.tocai;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
;
import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;
import com.example.tocai.server.models.SingerModels;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MusicoRepertorioActivity extends AppCompatActivity {

    private static class MusicaItem {
        final String uuid;
        final String titulo;
        final String artista;

        MusicaItem(String uuid, String titulo, String artista) {
            this.uuid = uuid;
            this.titulo = titulo;
            this.artista = artista;
        }
    }

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private final List<MusicaItem> musicas = new ArrayList<>();

    private EditText edtTitulo, edtArtista;
    private TextView tvVazio, tvContagem;
    private RepertorioAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_musico_repertorio);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        conta = repo.contaLogada();
        if (conta == null || !Repositorio.TIPO_MUSICO.equals(Repositorio.texto(conta, "tipo"))) {
            repo.sair(this);
            return;
        }

        edtTitulo = findViewById(R.id.edtTituloMusica);
        edtArtista = findViewById(R.id.edtArtistaMusica);
        tvVazio = findViewById(R.id.tvRepertorioVazio);
        tvContagem = findViewById(R.id.tvContagem);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        findViewById(R.id.btnAdicionarMusica).setOnClickListener(v -> adicionar());
        edtArtista.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                adicionar();
                return true;
            }
            return false;
        });

        adapter = new RepertorioAdapter(musicas, this::confirmarRemocao);
        ((RecyclerView) findViewById(R.id.rvRepertorio)).setAdapter(adapter);

        carregarCacheLocal();
        atualizarTela();
        carregarDaApi();
    }

    private void carregarCacheLocal() {
        musicas.clear();
        JSONArray rep = conta.optJSONArray("repertorio");
        if (rep == null) return;
        for (int i = 0; i < rep.length(); i++) {
            JSONObject o = rep.optJSONObject(i);
            if (o != null) {
                musicas.add(new MusicaItem(
                        o.optString("uuid", ""),
                        o.optString("titulo"),
                        o.optString("artista")
                ));
            } else {
                String texto = rep.optString(i);
                int corte = texto.indexOf(" - ");
                musicas.add(corte > 0
                        ? new MusicaItem("", texto.substring(0, corte), texto.substring(corte + 3))
                        : new MusicaItem("", texto, ""));
            }
        }
    }

    private void carregarDaApi() {
        api.getMyRepertoire().enqueue(new Callback<SingerModels.RepertoireListResponse>() {
            @Override
            public void onResponse(
                    Call<SingerModels.RepertoireListResponse> call,
                    Response<SingerModels.RepertoireListResponse> response
            ) {
                if (response.isSuccessful() && response.body() != null && response.body().songs != null) {
                    musicas.clear();
                    for (SingerModels.RepertoireSong s : response.body().songs) {
                        musicas.add(new MusicaItem(
                                s.uuid != null ? s.uuid : "",
                                s.title != null ? s.title : "",
                                s.artist != null ? s.artist : ""
                        ));
                    }
                    salvarCacheLocal();
                    atualizarTela();
                } else if (response.code() == 401) {
                    Toast.makeText(MusicoRepertorioActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                    repo.sair(MusicoRepertorioActivity.this);
                }
            }

            @Override
            public void onFailure(Call<SingerModels.RepertoireListResponse> call, Throwable t) {
                // Mantém cache local se a API estiver indisponível
            }
        });
    }

    private void salvarCacheLocal() {
        JSONArray rep = new JSONArray();
        try {
            for (MusicaItem m : musicas) {
                JSONObject o = new JSONObject();
                o.put("uuid", m.uuid);
                o.put("titulo", m.titulo);
                o.put("artista", m.artista);
                rep.put(o);
            }
            conta.put("repertorio", rep);
        } catch (JSONException ignored) {
        }
        repo.atualizarConta(conta);
    }

    private void adicionar() {
        String titulo = edtTitulo.getText().toString().trim();
        String artista = edtArtista.getText().toString().trim();

        if (titulo.isEmpty()) {
            edtTitulo.setError("Informe o nome da música");
            edtTitulo.requestFocus();
            return;
        }
        for (MusicaItem m : musicas) {
            if (m.titulo.equalsIgnoreCase(titulo) && m.artista.equalsIgnoreCase(artista)) {
                Toast.makeText(this, "Essa música já está no seu repertório", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        api.addMyRepertoireSong(new SingerModels.AddRepertoireSongRequest(titulo, artista))
                .enqueue(new Callback<SingerModels.AddRepertoireSongResponse>() {
                    @Override
                    public void onResponse(
                            Call<SingerModels.AddRepertoireSongResponse> call,
                            Response<SingerModels.AddRepertoireSongResponse> response
                    ) {
                        if (response.isSuccessful() && response.body() != null) {
                            SingerModels.RepertoireSong criada = response.body().song;
                            String uuid = criada != null && criada.uuid != null ? criada.uuid : "";
                            String t = criada != null && criada.title != null ? criada.title : titulo;
                            String a = criada != null && criada.artist != null ? criada.artist : artista;

                            musicas.add(0, new MusicaItem(uuid, t, a));
                            salvarCacheLocal();
                            edtTitulo.setText("");
                            edtArtista.setText("");
                            edtTitulo.requestFocus();
                            atualizarTela();
                        } else {
                            Toast.makeText(MusicoRepertorioActivity.this, "Erro ao adicionar (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<SingerModels.AddRepertoireSongResponse> call, Throwable t) {
                        Toast.makeText(MusicoRepertorioActivity.this, "Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmarRemocao(int posicao) {
        if (posicao < 0 || posicao >= musicas.size()) return;
        MusicaItem m = musicas.get(posicao);
        new AlertDialog.Builder(this)
                .setTitle("Remover música")
                .setMessage("Tirar \"" + m.titulo + "\" do repertório?")
                .setPositiveButton("Remover", (d, w) -> removerDaApi(posicao, m))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void removerDaApi(int posicao, MusicaItem m) {
        if (m.uuid == null || m.uuid.isEmpty()) {
            if (posicao >= 0 && posicao < musicas.size()) {
                musicas.remove(posicao);
                salvarCacheLocal();
                atualizarTela();
            }
            return;
        }

        api.removeMyRepertoireSong(m.uuid).enqueue(new Callback<BarModels.MessageResponse>() {
            @Override
            public void onResponse(
                    Call<BarModels.MessageResponse> call,
                    Response<BarModels.MessageResponse> response
            ) {
                if (response.isSuccessful()) {
                    if (posicao >= 0 && posicao < musicas.size()) {
                        musicas.remove(posicao);
                        salvarCacheLocal();
                        atualizarTela();
                    }
                } else {
                    Toast.makeText(MusicoRepertorioActivity.this, "Erro ao remover (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<BarModels.MessageResponse> call, Throwable t) {
                Toast.makeText(MusicoRepertorioActivity.this, "Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void atualizarTela() {
        adapter.notifyDataSetChanged();
        tvVazio.setVisibility(musicas.isEmpty() ? View.VISIBLE : View.GONE);
        tvContagem.setText(musicas.size() == 1 ? "1 música no repertório"
                : musicas.size() + " músicas no repertório");
    }

    static class RepertorioAdapter extends RecyclerView.Adapter<RepertorioAdapter.VH> {

        interface AoRemover {
            void remover(int posicao);
        }

        private final List<MusicaItem> itens;
        private final AoRemover aoRemover;

        RepertorioAdapter(List<MusicaItem> itens, AoRemover aoRemover) {
            this.itens = itens;
            this.aoRemover = aoRemover;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_repertorio, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            MusicaItem m = itens.get(position);
            h.titulo.setText(m.titulo);
            h.artista.setText(m.artista);
            h.artista.setVisibility(m.artista.isEmpty() ? View.GONE : View.VISIBLE);
            h.remover.setOnClickListener(v -> aoRemover.remover(h.getBindingAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return itens.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView titulo, artista;
            final Button remover;

            VH(@NonNull View v) {
                super(v);
                titulo = v.findViewById(R.id.tvTituloRep);
                artista = v.findViewById(R.id.tvArtistaRep);
                remover = v.findViewById(R.id.btnRemoverRep);
            }
        }
    }
}