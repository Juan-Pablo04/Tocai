package com.example.tocai;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.ClientModels;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ClientePresencaActivity extends AppCompatActivity {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 10;

    private Repositorio repository;
    private ApiService apiService;

    private EditText codeEditText;
    private String barUuid;
    private String destination;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_cliente2);
        Janela.ajustar(this);

        repository = new Repositorio(this);
        apiService = ApiClient.getService(this);

        barUuid = getIntent().getStringExtra("estabId");
        destination = getIntent().getStringExtra("destino");

        if (barUuid == null || barUuid.isEmpty()) {
            finish();
            return;
        }

        codeEditText = findViewById(R.id.edtCodigoPresenca);
        loadBarInfo();

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        findViewById(R.id.btnConfirmarCodigo).setOnClickListener(v -> verifyPresenceByCode());
        findViewById(R.id.btnUsarLocalizacao).setOnClickListener(v -> requestLocationPermission());
    }

    private void loadBarInfo() {
        apiService.getBarDashboard(barUuid, null)
                .enqueue(new Callback<ClientModels.BarDashboardResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ClientModels.BarDashboardResponse> call,
                                           @NonNull Response<ClientModels.BarDashboardResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().bar != null) {
                            String barName = response.body().bar.name;
                            ((TextView) findViewById(R.id.tvDescricao)).setText(
                                    "Para solicitar ou hypar, confirme que está na " + barName
                                            + ": digite o código da apresentação (veja no bar) ou use sua localização."
                            );
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ClientModels.BarDashboardResponse> call, @NonNull Throwable t) {
                        // Mantém texto padrão do layout
                    }
                });
    }

    // =========================================================================
    // 1. VALIDAÇÃO POR CÓDIGO
    // =========================================================================

    private void verifyPresenceByCode() {
        String code = codeEditText.getText().toString().trim();
        if (code.isEmpty()) {
            codeEditText.setError("Informe o código da apresentação");
            codeEditText.requestFocus();
            return;
        }

        apiService.verifyPresence(barUuid, ClientModels.VerifyPresenceRequest.byCode(code))
                .enqueue(new Callback<ClientModels.VerifyPresenceResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ClientModels.VerifyPresenceResponse> call,
                                           @NonNull Response<ClientModels.VerifyPresenceResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().confirmed) {
                            onPresenceConfirmed();
                        } else {
                            codeEditText.setError("Código inválido");
                            codeEditText.requestFocus();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ClientModels.VerifyPresenceResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede ao validar código", Toast.LENGTH_SHORT);
                    }
                });
    }

    // =========================================================================
    // 2. VALIDAÇÃO POR LOCALIZAÇÃO (GPS)
    // =========================================================================

    private void requestLocationPermission() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
            return;
        }
        verifyPresenceByLocation();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != LOCATION_PERMISSION_REQUEST_CODE) return;

        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            verifyPresenceByLocation();
        } else {
            showToast("Permissão de localização negada", Toast.LENGTH_SHORT);
        }
    }

    private Location getLastKnownLocation() {
        LocationManager locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        Location bestLocation = null;

        try {
            for (String provider : locationManager.getProviders(true)) {
                Location location = locationManager.getLastKnownLocation(provider);
                if (location != null && (bestLocation == null || location.getTime() > bestLocation.getTime())) {
                    bestLocation = location;
                }
            }
        } catch (SecurityException e) {
            return null;
        }
        return bestLocation;
    }

    private void verifyPresenceByLocation() {
        Location currentLocation = getLastKnownLocation();
        if (currentLocation == null) {
            showToast("Não foi possível obter sua localização. Ative o GPS e tente de novo.", Toast.LENGTH_LONG);
            return;
        }

        ClientModels.VerifyPresenceRequest request = ClientModels.VerifyPresenceRequest.byLocation(
                currentLocation.getLatitude(),
                currentLocation.getLongitude()
        );

        apiService.verifyPresence(barUuid, request)
                .enqueue(new Callback<ClientModels.VerifyPresenceResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<ClientModels.VerifyPresenceResponse> call,
                                           @NonNull Response<ClientModels.VerifyPresenceResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().confirmed) {
                            onPresenceConfirmed();
                        } else {
                            showToast("Você parece estar longe do bar ou o bar não tem GPS cadastrado.", Toast.LENGTH_LONG);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ClientModels.VerifyPresenceResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede ao verificar localização", Toast.LENGTH_SHORT);
                    }
                });
    }

    // =========================================================================
    // 3. CONFIRMAÇÃO E REDIRECIONAMENTO
    // =========================================================================

    private void onPresenceConfirmed() {
        repository.confirmarPresenca(barUuid);
        showToast("Presença confirmada!", Toast.LENGTH_SHORT);

        if (!"voltar".equals(destination)) {
            Intent intent = new Intent(this, ClienteSolicitarActivity.class);
            intent.putExtra("estabId", barUuid);
            startActivity(intent);
        }
        finish();
    }

    private void showToast(String message, int duration) {
        Toast.makeText(this, message, duration).show();
    }
}