package com.example.tocai;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;
import com.example.tocai.server.models.ClientModels;
import com.example.tocai.server.models.SingerModels;
import com.google.android.material.button.MaterialButtonToggleGroup;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Tela onde o cliente escolhe a música que deseja pedir.
 * Modo Livre: repertório do músico + busca aberta no Deezer.
 * Modo Repertório: apenas músicas cadastradas pelo músico.
 */
public class ClienteSolicitarActivity extends AppCompatActivity {

    private static final long SEARCH_DEBOUNCE_MS = 450;

    private static final String[][] DEFAULT_SUGGESTIONS = {
            {"Evidências", "Chitãozinho & Xororó"},
            {"Notificação Preferida", "Zé Neto & Cristiano"},
            {"Anna Júlia", "Los Hermanos"},
            {"Trem-Bala", "Ana Vilela"},
            {"Tempo Perdido", "Legião Urbana"},
            {"Tocando em Frente", "Almir Sater"},
            {"Wonderwall", "Oasis"},
            {"Como É Grande o Meu Amor por Você", "Roberto Carlos"},
    };

    static class SongItem {
        final String title;
        final String artist;

        SongItem(String title, String artist) {
            this.title = title;
            this.artist = artist;
        }
    }

    private Repositorio repository;
    private ApiService apiService;

    private String barUuid;
    private ClientModels.ActiveShow activeShow;
    private final List<SongItem> singerRepertoireList = new ArrayList<>();
    private final List<SongItem> currentBaseList = new ArrayList<>();

    private boolean isRepertoireOnlyMode;
    private boolean isRepertoireTabSelected = true;

    private SongAdapter songAdapter;
    private EditText searchEditText;
    private TextView searchStatusTextView;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService networkExecutor = Executors.newSingleThreadExecutor();
    private Runnable pendingSearchRunnable;
    private int searchSequenceId = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_cliente3);
        Janela.ajustar(this);

        repository = new Repositorio(this);
        apiService = ApiClient.getService(this);
        barUuid = getIntent().getStringExtra("estabId");

        if (barUuid == null || barUuid.isEmpty()) {
            finish();
            return;
        }

        if (!repository.presencaConfirmada(barUuid)) {
            Intent intent = new Intent(this, ClientePresencaActivity.class);
            intent.putExtra("estabId", barUuid);
            intent.putExtra("destino", "solicitar");
            startActivity(intent);
            finish();
            return;
        }

        bindViews();
        loadShowAndRepertoire();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacksAndMessages(null);
        networkExecutor.shutdownNow();
    }

    // =========================================================================
    // 1. INICIALIZAÇÃO E CARREGAMENTO DO SHOW
    // =========================================================================

    private void bindViews() {
        searchEditText = findViewById(R.id.edtBusca);
        searchStatusTextView = findViewById(R.id.tvStatusBusca);
        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());

        songAdapter = new SongAdapter(this::submitSongRequest);
        ((RecyclerView) findViewById(R.id.rvMusicas)).setAdapter(songAdapter);

        setupSearchListeners();
    }

    private void loadShowAndRepertoire() {
        apiService.getBarDashboard(barUuid, null)
                .enqueue(new Callback<ClientModels.BarDashboardResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ClientModels.BarDashboardResponse> call,
                                           @NonNull Response<ClientModels.BarDashboardResponse> response) {
                        if (!response.isSuccessful() || response.body() == null || response.body().activeShow == null) {
                            showToast("Nenhuma apresentação agendada por enquanto", Toast.LENGTH_SHORT);
                            finish();
                            return;
                        }

                        activeShow = response.body().activeShow;
                        singerRepertoireList.clear();

                        if (response.body().repertoire != null) {
                            for (SingerModels.RepertoireSong song : response.body().repertoire) {
                                singerRepertoireList.add(new SongItem(song.title, song.artist));
                            }
                        }

                        configureModeAndTabs();
                    }

                    @Override
                    public void onFailure(@NonNull Call<ClientModels.BarDashboardResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede ao carregar repertório", Toast.LENGTH_SHORT);
                        finish();
                    }
                });
    }

    private void configureModeAndTabs() {
        isRepertoireOnlyMode = "repertorio".equalsIgnoreCase(activeShow.mode);

        ((TextView) findViewById(R.id.tvModoChip)).setText(
                isRepertoireOnlyMode ? "Modo Repertório" : "Modo Livre"
        );
        ((TextView) findViewById(R.id.tvModoDescricao)).setText(
                isRepertoireOnlyMode
                        ? "Escolha entre as músicas do músico."
                        : "Busque qualquer música no Deezer."
        );

        MaterialButtonToggleGroup tabsGroup = findViewById(R.id.toggleAbas);
        tabsGroup.setVisibility(isRepertoireOnlyMode ? View.GONE : View.VISIBLE);
        tabsGroup.check(R.id.btnAbaRepertorio);

        isRepertoireTabSelected = true;
        loadCurrentBaseList();
        renderSongs(currentBaseList);

        if (isRepertoireTabSelected && currentBaseList.isEmpty()) {
            setSearchStatus("O músico ainda não cadastrou músicas no repertório.");
        }

        tabsGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            isRepertoireTabSelected = (checkedId == R.id.btnAbaRepertorio);
            searchEditText.setHint(isRepertoireTabSelected
                    ? "🔍  Buscar no repertório"
                    : "🔍  Buscar música ou artista");
            loadCurrentBaseList();
            scheduleSearchImmediately(searchEditText.getText().toString().trim());
        });
    }

    private void setupSearchListeners() {
        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                scheduleSearch(s.toString().trim());
            }
        });

        searchEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                scheduleSearchImmediately(searchEditText.getText().toString().trim());
                return true;
            }
            return false;
        });
    }

    // =========================================================================
    // 2. FILTRAGEM LOCAL E BUSCA NO DEEZER
    // =========================================================================

    private void loadCurrentBaseList() {
        currentBaseList.clear();
        if (isRepertoireTabSelected) {
            currentBaseList.addAll(singerRepertoireList);
        } else {
            for (String[] suggestion : DEFAULT_SUGGESTIONS) {
                currentBaseList.add(new SongItem(suggestion[0], suggestion[1]));
            }
        }
    }

    private List<SongItem> filterSongsLocally(List<SongItem> source, String query) {
        if (query.isEmpty()) return source;
        String lowerQuery = query.toLowerCase(Locale.getDefault());
        List<SongItem> filtered = new ArrayList<>();

        for (SongItem song : source) {
            if (song.title.toLowerCase(Locale.getDefault()).contains(lowerQuery)
                    || song.artist.toLowerCase(Locale.getDefault()).contains(lowerQuery)) {
                filtered.add(song);
            }
        }
        return filtered;
    }

    private void scheduleSearch(String query) {
        triggerSearch(query, SEARCH_DEBOUNCE_MS);
    }

    private void scheduleSearchImmediately(String query) {
        triggerSearch(query, 0);
    }

    private void triggerSearch(String query, long delayMs) {
        if (pendingSearchRunnable != null) {
            mainHandler.removeCallbacks(pendingSearchRunnable);
        }
        searchSequenceId++;

        if (isRepertoireTabSelected) {
            List<SongItem> matches = filterSongsLocally(currentBaseList, query);
            renderSongs(matches);
            if (currentBaseList.isEmpty()) {
                setSearchStatus("O músico ainda não cadastrou músicas no repertório.");
            } else {
                setSearchStatus(matches.isEmpty() ? "Nenhuma música do repertório encontrada." : null);
            }
            return;
        }

        if (query.length() < 2) {
            renderSongs(currentBaseList);
            setSearchStatus(null);
            return;
        }

        pendingSearchRunnable = () -> searchDeezerAsync(query);
        mainHandler.postDelayed(pendingSearchRunnable, delayMs);
    }

    private void searchDeezerAsync(String query) {
        final int currentSearchId = ++searchSequenceId;
        setSearchStatus("Buscando…");

        networkExecutor.execute(() -> {
            List<SongItem> results = null;
            try {
                results = fetchFromDeezerApi(query);
            } catch (Exception ignored) {
                // Tratado abaixo como fallback offline
            }

            final List<SongItem> finalResults = results;
            runOnUiThread(() -> {
                if (isFinishing() || currentSearchId != searchSequenceId) return;

                if (finalResults == null) {
                    renderSongs(filterSongsLocally(currentBaseList, query));
                    setSearchStatus("Sem conexão com a busca. Mostrando sugestões.");
                } else {
                    renderSongs(finalResults);
                    setSearchStatus(finalResults.isEmpty() ? "Nenhuma música encontrada." : null);
                }
            });
        });
    }

    private List<SongItem> fetchFromDeezerApi(String query) throws IOException {
        URL url = new URL("https://api.deezer.com/search?limit=25&q="
                + URLEncoder.encode(query, "UTF-8"));
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);

        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + connection.getResponseCode());
            }

            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }

            JSONObject root = new JSONObject(body.toString());
            JSONArray dataArray = root.optJSONArray("data");
            List<SongItem> songs = new ArrayList<>();
            Set<String> seenKeys = new HashSet<>();

            if (dataArray == null) return songs;

            for (int i = 0; i < dataArray.length(); i++) {
                JSONObject track = dataArray.optJSONObject(i);
                if (track == null) continue;

                String title = track.optString("title_short", track.optString("title"));
                JSONObject artistObj = track.optJSONObject("artist");
                String artistName = (artistObj == null) ? "" : artistObj.optString("name");
                String uniqueKey = (title + "|" + artistName).toLowerCase(Locale.ROOT);

                if (!title.isEmpty() && seenKeys.add(uniqueKey)) {
                    songs.add(new SongItem(title, artistName));
                }
            }
            return songs;
        } catch (JSONException e) {
            throw new IOException(e);
        } finally {
            connection.disconnect();
        }
    }

    // =========================================================================
    // 3. ENVIO DO PEDIDO PARA A API
    // =========================================================================

    private void submitSongRequest(SongItem song) {
        if (activeShow == null) return;

        String requesterId = getRequesterIdentifier();
        ClientModels.SongRequestBody requestBody = new ClientModels.SongRequestBody(
                requesterId,
                song.title,
                song.artist
        );

        apiService.addSongRequest(activeShow.uuid, requestBody)
                .enqueue(new Callback<BarModels.MessageResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<BarModels.MessageResponse> call,
                                           @NonNull Response<BarModels.MessageResponse> response) {
                        if (response.isSuccessful()) {
                            showToast("Pedido enviado!", Toast.LENGTH_SHORT);
                            finish();
                        } else if (response.code() == 409) {
                            showToast("Essa música já está na fila. Dê um hype nela!", Toast.LENGTH_LONG);
                            finish();
                        } else {
                            showToast("Não foi possível enviar o pedido", Toast.LENGTH_SHORT);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<BarModels.MessageResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede ao enviar pedido", Toast.LENGTH_SHORT);
                    }
                });
    }

    private String getRequesterIdentifier() {
        JSONObject account = repository.contaLogada();
        if (account != null) {
            String apiUuid = Repositorio.texto(account, "apiUuid");
            if (!apiUuid.isEmpty()) return apiUuid;
        }
        return repository.idCliente();
    }

    private void renderSongs(List<SongItem> songs) {
        songAdapter.updateItems(songs);
    }

    private void setSearchStatus(String message) {
        searchStatusTextView.setText(message);
        searchStatusTextView.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    private void showToast(String message, int duration) {
        Toast.makeText(this, message, duration).show();
    }

    // =========================================================================
    // ADAPTER DA LISTA DE MÚSICAS
    // =========================================================================

    static class SongAdapter extends RecyclerView.Adapter<SongAdapter.SongViewHolder> {

        interface OnSongSelectListener {
            void onSongSelected(SongItem song);
        }

        private final List<SongItem> items = new ArrayList<>();
        private final OnSongSelectListener listener;

        SongAdapter(OnSongSelectListener listener) {
            this.listener = listener;
        }

        void updateItems(List<SongItem> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public SongViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_musica, parent, false);
            return new SongViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull SongViewHolder holder, int position) {
            SongItem song = items.get(position);
            holder.titleText.setText(song.title);
            holder.artistText.setText(song.artist);
            holder.artistText.setVisibility(song.artist.isEmpty() ? View.GONE : View.VISIBLE);
            holder.addButton.setOnClickListener(v -> listener.onSongSelected(song));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class SongViewHolder extends RecyclerView.ViewHolder {
            final TextView titleText;
            final TextView artistText;
            final Button addButton;

            SongViewHolder(@NonNull View itemView) {
                super(itemView);
                titleText = itemView.findViewById(R.id.tvTituloMusica);
                artistText = itemView.findViewById(R.id.tvArtistaMusica);
                addButton = itemView.findViewById(R.id.btnAdicionar);
            }
        }
    }
}