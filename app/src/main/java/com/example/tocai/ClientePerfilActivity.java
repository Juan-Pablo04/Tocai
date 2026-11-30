package com.example.tocai;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.ClientModels;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONException;
import org.json.JSONObject;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ClientePerfilActivity extends AppCompatActivity {

    private Repositorio repository;
    private ApiService apiService;
    private JSONObject account;

    private EditText nameEditText;
    private TextView nameHeaderTextView;

    private final ActivityResultLauncher<ScanOptions> qrCodeLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    openBarFromQr(result.getContents());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_cliente4);
        Janela.ajustar(this);

        repository = new Repositorio(this);
        apiService = ApiClient.getService(this);

        nameEditText = findViewById(R.id.edtNomePerfil);
        nameHeaderTextView = findViewById(R.id.tvNomePerfil);

        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshProfileState();
    }

    private void setupListeners() {
        findViewById(R.id.btnLerQrPerfil).setOnClickListener(v -> startQrScanner());
        findViewById(R.id.btnSalvarPerfilCliente).setOnClickListener(v -> saveProfileName());
        findViewById(R.id.btnSairCliente).setOnClickListener(v -> repository.sair(this));
        findViewById(R.id.btnSairAppCliente).setOnClickListener(v -> finishAffinity());
        findViewById(R.id.btnSairAppSemLogin).setOnClickListener(v -> finishAffinity());
        findViewById(R.id.btnEntrarPerfil).setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("retornar", true);
            startActivity(intent);
        });
    }

    private void refreshProfileState() {
        account = repository.contaLogada();
        boolean isLoggedIn = (account != null);

        findViewById(R.id.svPerfil).setVisibility(isLoggedIn ? View.VISIBLE : View.GONE);
        findViewById(R.id.blocoSemLogin).setVisibility(isLoggedIn ? View.GONE : View.VISIBLE);

        if (!isLoggedIn) return;

        String currentName = Repositorio.texto(account, "nome");
        nameEditText.setText(currentName);
        nameHeaderTextView.setText(currentName);
        ((TextView) findViewById(R.id.tvEmailPerfil)).setText(Repositorio.texto(account, "email"));
    }

    private void saveProfileName() {
        if (account == null) return;

        String newName = nameEditText.getText().toString().trim();
        if (newName.isEmpty()) {
            nameEditText.setError("Informe o seu nome");
            nameEditText.requestFocus();
            return;
        }

        apiService.updateMyClientProfile(new ClientModels.UpdateClientRequest(newName))
                .enqueue(new Callback<ClientModels.ClientAuthResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ClientModels.ClientAuthResponse> call,
                                           @NonNull Response<ClientModels.ClientAuthResponse> response) {
                        if (response.isSuccessful()) {
                            updateLocalNameCache(newName);
                            nameHeaderTextView.setText(newName);
                            Toast.makeText(ClientePerfilActivity.this, "Perfil salvo", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(ClientePerfilActivity.this, "Erro ao salvar perfil", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ClientModels.ClientAuthResponse> call, @NonNull Throwable t) {
                        Toast.makeText(ClientePerfilActivity.this, "Erro de rede", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void updateLocalNameCache(String newName) {
        try {
            account.put("nome", newName);
            repository.atualizarConta(account);
        } catch (JSONException ignored) {
        }
    }

    private void startQrScanner() {
        ScanOptions options = new ScanOptions();
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        options.setPrompt("Aponte a câmera para o QR Code do bar");
        options.setBeepEnabled(false);
        options.setOrientationLocked(false);
        options.setCaptureActivity(LeitorQrActivity.class);
        qrCodeLauncher.launch(options);
    }

    private void openBarFromQr(String content) {
        Uri uri = (content == null) ? null : Uri.parse(content.trim());
        if (uri == null || !"tocai".equals(uri.getScheme()) || !"bar".equals(uri.getHost())
                || uri.getLastPathSegment() == null) {
            Toast.makeText(this, "Esse QR Code não é de um estabelecimento do Tocaí", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(this, ClienteEstabelecimentoActivity.class);
        intent.setData(uri);
        startActivity(intent);
    }
}