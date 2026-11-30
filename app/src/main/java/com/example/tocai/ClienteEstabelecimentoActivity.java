package com.example.tocai;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;
import com.example.tocai.server.models.ClientModels;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ClienteEstabelecimentoActivity extends AppCompatActivity {

    private Repositorio repository;
    private ApiService apiService;

    private String barUuid;
    private boolean isReady = false;
    private ClientModels.ActiveShow activeShow;

    private LinearLayout queueContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new Repositorio(this);
        apiService = ApiClient.getService(this);

        barUuid = extractBarUuidFromIntent();
        if (barUuid == null || barUuid.isEmpty()) {
            showToast("Estabelecimento não encontrado", Toast.LENGTH_LONG);
            finish();
            return;
        }

        setContentView(R.layout.tela_cliente1);
        Janela.ajustar(this);
        isReady = true;

        bindViewsAndListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isReady) return;
        ((MaterialButtonToggleGroup) findViewById(R.id.menuInferior)).check(R.id.btnInicio);
        loadBarDashboard();
    }

    // =========================================================================
    // 1. INICIALIZAÇÃO
    // =========================================================================

    private String extractBarUuidFromIntent() {
        Uri uri = getIntent().getData();
        if (uri != null && uri.getLastPathSegment() != null) {
            return uri.getLastPathSegment();
        }
        return getIntent().getStringExtra("estabId");
    }

    private void bindViewsAndListeners() {
        queueContainer = findViewById(R.id.llFila);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        findViewById(R.id.btnSolicitar).setOnClickListener(v -> handleRequestMusicClick());
        findViewById(R.id.btnPerfilCliente).setOnClickListener(v -> openClientProfile());
        findViewById(R.id.btnHistoricoCliente).setOnClickListener(v -> openBarHistory());
    }

    // =========================================================================
    // 2. CARREGAMENTO DE DADOS DO SERVIDOR
    // =========================================================================

    private void loadBarDashboard() {
        String requesterId = getRequesterIdentifier();

        apiService.getBarDashboard(barUuid, requesterId)
                .enqueue(new Callback<ClientModels.BarDashboardResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ClientModels.BarDashboardResponse> call,
                                           @NonNull Response<ClientModels.BarDashboardResponse> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            showToast("Estabelecimento não encontrado", Toast.LENGTH_LONG);
                            finish();
                            return;
                        }

                        try {
                            renderDashboard(response.body(), requesterId);
                        } catch (Exception e) {
                            android.util.Log.e("ClienteEstab", "Erro ao renderizar dashboard", e);
                            showToast("Erro na tela: " + e.getMessage(), Toast.LENGTH_LONG);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ClientModels.BarDashboardResponse> call, @NonNull Throwable t) {
                        android.util.Log.e("ClienteEstab", "Falha de rede no dashboard", t);
                        showToast("Erro de rede ao carregar estabelecimento", Toast.LENGTH_SHORT);
                    }
                });
    }
    private void renderDashboard(ClientModels.BarDashboardResponse dashboard, String requesterId) {
        String barName = (dashboard.bar != null && dashboard.bar.name != null)
                ? dashboard.bar.name : "Estabelecimento";
        ((TextView) findViewById(R.id.tvTituloTela)).setText(barName);
        ((TextView) findViewById(R.id.tvNomeEstabelecimento)).setText(barName);

        activeShow = dashboard.activeShow;

        View nowPlayingCard = findViewById(R.id.cardTocandoAgora);
        View emptyShowText = findViewById(R.id.tvSemApresentacao);
        View[] queueViews = {
                findViewById(R.id.tvFilaTitulo),
                findViewById(R.id.tvFilaSubtitulo),
                queueContainer,
                findViewById(R.id.tvFilaVazia)
        };

        if (activeShow == null) {
            nowPlayingCard.setVisibility(View.GONE);
            emptyShowText.setVisibility(View.VISIBLE);
            for (View view : queueViews) view.setVisibility(View.GONE);
            return;
        }

        nowPlayingCard.setVisibility(View.VISIBLE);
        emptyShowText.setVisibility(View.GONE);
        for (View view : queueViews) view.setVisibility(View.VISIBLE);

        boolean isRepertoireMode = "repertorio".equalsIgnoreCase(activeShow.mode);

        TextView statusView = findViewById(R.id.tvStatusApresentacao);
        statusView.setText("● Tocando agora");
        statusView.setTextColor(Color.parseColor("#4ADE80"));

        TextView dateView = findViewById(R.id.tvDataApresentacao);
        dateView.setText(activeShow.date != null ? activeShow.date : "");
        dateView.setVisibility(View.GONE);

        ((TextView) findViewById(R.id.tvMusicoAgora)).setText(
                activeShow.singer_name != null ? activeShow.singer_name : "Músico"
        );
        ((TextView) findViewById(R.id.tvModoChip)).setText(
                isRepertoireMode ? "Modo Repertório" : "Modo Livre"
        );
        ((TextView) findViewById(R.id.tvModoDescricao)).setText(
                (isRepertoireMode ? "só as músicas do músico" : "qualquer música") + " · ★ sem notas"
        );

        renderQueue(dashboard.queue, dashboard.usedHypes, activeShow.hype_limit, requesterId);
    }

    // =========================================================================
    // 3. RENDERIZAÇÃO DA FILA DE MÚSICAS
    // =========================================================================

    private void renderQueue(List<ClientModels.SongQueueItem> queue, int usedHypes,
                             int hypeLimit, String requesterId) {
        int size = (queue != null) ? queue.size() : 0;

        ((TextView) findViewById(R.id.tvFilaTitulo)).setText("Fila de músicas (" + size + ")");
        ((TextView) findViewById(R.id.tvFilaSubtitulo)).setText(
                "Mais hypes sobem na fila. Seus hypes: " + usedHypes + " de " + hypeLimit + "."
        );
        findViewById(R.id.tvFilaVazia).setVisibility(size == 0 ? View.VISIBLE : View.GONE);

        queueContainer.removeAllViews();
        if (queue == null) return;

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < queue.size(); i++) {
            ClientModels.SongQueueItem itemData = queue.get(i);
            View itemView = inflater.inflate(R.layout.item_fila, queueContainer, false);
            bindQueueItemView(itemView, itemData, i + 1, requesterId);
            queueContainer.addView(itemView);
        }
    }

    private void bindQueueItemView(View itemView, ClientModels.SongQueueItem songItem,
                                   int position, String requesterId) {
        boolean isOwnRequest = requesterId.equalsIgnoreCase(songItem.requester_id);

        TextView positionText = itemView.findViewById(R.id.tvPosicao);
        TextView titleText = itemView.findViewById(R.id.tvTituloMusica);
        TextView detailText = itemView.findViewById(R.id.tvDetalheMusica);
        Button hypeButton = itemView.findViewById(R.id.btnHype);
        View ownActionsRow = itemView.findViewById(R.id.linhaAcoesMeu);
        Button ownHypeButton = itemView.findViewById(R.id.btnHypeMeu);
        Button cancelButton = itemView.findViewById(R.id.btnCancelarPedido);

        positionText.setText(String.valueOf(position));
        titleText.setText(songItem.title);

        String detail = "▲ " + songItem.hype_count + " hype(s)";
        if (songItem.artist != null && !songItem.artist.isEmpty()) {
            detail += " · " + songItem.artist;
        }
        detailText.setText(detail);

        View.OnClickListener onHypeClick = v -> handleHypeRequest(songItem.uuid);

        if (isOwnRequest) {
            itemView.setBackgroundResource(R.drawable.bg_pedido_meu);
            positionText.setBackgroundResource(R.drawable.bg_rank_meu);
            positionText.setTextColor(Color.WHITE);
            detailText.setTextColor(Color.parseColor("#FFE0E0"));

            hypeButton.setVisibility(View.GONE);
            ownActionsRow.setVisibility(View.VISIBLE);

            configureHypeButton(ownHypeButton, songItem.user_hyped);
            ownHypeButton.setOnClickListener(onHypeClick);
            cancelButton.setOnClickListener(v -> confirmCancelRequest(songItem.uuid, songItem.title));
        } else {
            configureHypeButton(hypeButton, songItem.user_hyped);
            hypeButton.setOnClickListener(onHypeClick);
        }
    }

    private void configureHypeButton(Button button, boolean isAlreadyHyped) {
        button.setText(isAlreadyHyped ? "✓ Hypado" : "▲ Hype");
        button.setEnabled(!isAlreadyHyped);
        button.setAlpha(isAlreadyHyped ? 0.6f : 1f);
    }

    // =========================================================================
    // 4. AÇÕES DE HYPE E CANCELAMENTO
    // =========================================================================

    private void handleHypeRequest(String requestUuid) {
        if (repository.contaLogada() == null) {
            promptLoginForHype();
            return;
        }

        if (!repository.presencaConfirmada(barUuid)) {
            showToast("Confirme que você está no bar para dar hype", Toast.LENGTH_SHORT);
            navigateToPresenceVerification("voltar");
            return;
        }

        if (activeShow == null) return;

        apiService.hypeSongRequest(activeShow.uuid, requestUuid)
                .enqueue(new Callback<BarModels.MessageResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<BarModels.MessageResponse> call,
                                           @NonNull Response<BarModels.MessageResponse> response) {
                        if (response.isSuccessful()) {
                            loadBarDashboard();
                        } else if (response.code() == 401) {
                            promptLoginForHype();
                        } else if (response.code() == 409) {
                            showToast("Você já deu hype nessa música", Toast.LENGTH_SHORT);
                        } else {
                            showToast("Limite de hypes atingido ou pedido indisponível", Toast.LENGTH_SHORT);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<BarModels.MessageResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede ao registrar hype", Toast.LENGTH_SHORT);
                    }
                });
    }

    private void confirmCancelRequest(String requestUuid, String songTitle) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Cancelar pedido?")
                .setMessage("\"" + songTitle + "\" será removida da fila.")
                .setNegativeButton("Manter", null)
                .setPositiveButton("Cancelar pedido", (dialog, which) -> cancelRequestOnServer(requestUuid))
                .show();
    }

    private void cancelRequestOnServer(String requestUuid) {
        if (activeShow == null) return;

        apiService.cancelSongRequest(activeShow.uuid, requestUuid, getRequesterIdentifier())
                .enqueue(new Callback<BarModels.MessageResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<BarModels.MessageResponse> call,
                                           @NonNull Response<BarModels.MessageResponse> response) {
                        if (response.isSuccessful()) {
                            showToast("Pedido cancelado", Toast.LENGTH_SHORT);
                            loadBarDashboard();
                        } else {
                            showToast("Não foi possível cancelar o pedido", Toast.LENGTH_SHORT);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<BarModels.MessageResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede ao cancelar pedido", Toast.LENGTH_SHORT);
                    }
                });
    }

    // =========================================================================
    // 5. NAVEGAÇÃO E IDENTIFICAÇÃO
    // =========================================================================

    private String getRequesterIdentifier() {
        JSONObject account = repository.contaLogada();
        if (account != null) {
            String apiUuid = Repositorio.texto(account, "apiUuid");
            if (!apiUuid.isEmpty()) return apiUuid;
        }
        return repository.idCliente();
    }

    private void navigateToPresenceVerification(String destination) {
        Intent intent = new Intent(this, ClientePresencaActivity.class);
        intent.putExtra("estabId", barUuid);
        intent.putExtra("destino", destination);
        startActivity(intent);
    }

    private void handleRequestMusicClick() {
        if (activeShow == null) {
            showToast("Nenhuma apresentação agendada por enquanto", Toast.LENGTH_SHORT);
            return;
        }

        if (repository.presencaConfirmada(barUuid)) {
            Intent intent = new Intent(this, ClienteSolicitarActivity.class);
            intent.putExtra("estabId", barUuid);
            startActivity(intent);
        } else {
            navigateToPresenceVerification("solicitar");
        }
    }

    private void openBarHistory() {
        Intent intent = new Intent(this, HistoricoActivity.class);
        intent.putExtra("cliente", true);
        intent.putExtra("estabId", barUuid);
        startActivity(intent);
    }

    private void openClientProfile() {
        startActivity(new Intent(this, ClientePerfilActivity.class));
    }

    private void promptLoginForHype() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Faça login para dar hype")
                .setMessage("Pedir música é livre, mas dar hype exige login ou cadastro.")
                .setNegativeButton("Agora não", null)
                .setPositiveButton("Entrar ou criar conta", (dialog, which) -> {
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.putExtra("retornar", true);
                    startActivity(intent);
                })
                .show();
    }

    private void showToast(String message, int duration) {
        Toast.makeText(this, message, duration).show();
    }
}