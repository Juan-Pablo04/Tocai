package com.example.tocai;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;


import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;

import org.json.JSONException;
import org.json.JSONObject;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DonoPerfilActivity extends AppCompatActivity {

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private EditText edtNome, edtCnpj, edtEndereco;
    private TextView tvNomePropriedade, tvProprietarioNota;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_dono2);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        conta = repo.contaLogada();

        if (conta == null) {
            repo.sair(this);
            return;
        }

        edtNome = findViewById(R.id.edtNomeEstabelecimento);
        edtCnpj = findViewById(R.id.edtCnpj);
        edtEndereco = findViewById(R.id.edtEndereco);
        tvNomePropriedade = findViewById(R.id.tvNomePropriedade);
        tvProprietarioNota = findViewById(R.id.tvProprietarioNota);

        // Preenche inicialmente com o cache local enquanto busca na API
        preencherCamposComContaLocal();

        findViewById(R.id.btnSalvarPerfil).setOnClickListener(v -> salvar());
        findViewById(R.id.btnQrCode).setOnClickListener(v ->
                startActivity(new Intent(this, DonoQrActivity.class)));
        findViewById(R.id.btnSair).setOnClickListener(v -> repo.sair(this));
        findViewById(R.id.btnSairApp).setOnClickListener(v -> finishAffinity());
        findViewById(R.id.btnApresentacoes).setOnClickListener(v ->
                Repositorio.ir(this, DonoApresentacoesActivity.class));

        carregarPerfilDaApi();
    }

    private void preencherCamposComContaLocal() {
        String estab = Repositorio.texto(conta, "estabelecimento");
        if (estab.isEmpty()) {
            estab = Repositorio.texto(conta, "nome");
        }
        edtNome.setText(estab);
        edtCnpj.setText(Repositorio.texto(conta, "cnpj"));
        edtEndereco.setText(Repositorio.texto(conta, "endereco"));
        atualizarCabecalho(estab, Repositorio.texto(conta, "owner"));
    }

    private void carregarPerfilDaApi() {
        api.getMyBar().enqueue(new Callback<BarModels.BarProfileResponse>() {
            @Override
            public void onResponse(
                    Call<BarModels.BarProfileResponse> call,
                    Response<BarModels.BarProfileResponse> response
            ) {
                if (response.isSuccessful() && response.body() != null && response.body().bar != null) {
                    BarModels.Bar bar = response.body().bar;

                    String nomeBar = bar.name != null ? bar.name : "";
                    String cnpj = bar.cnpj != null ? bar.cnpj : "";
                    String endereco = bar.address != null ? bar.address : "";
                    String dono = bar.owner != null && !bar.owner.isEmpty()
                            ? bar.owner
                            : Repositorio.texto(conta, "nome");

                    edtNome.setText(nomeBar);
                    edtCnpj.setText(cnpj);
                    edtEndereco.setText(endereco);
                    atualizarCabecalho(nomeBar, dono);

                    sincronizarContaLocal(nomeBar, cnpj, endereco, dono, bar.uuid);
                } else if (response.code() == 401) {
                    Toast.makeText(DonoPerfilActivity.this, "Sessão expirada. Faça login novamente.", Toast.LENGTH_SHORT).show();
                    repo.sair(DonoPerfilActivity.this);
                } else {
                    Toast.makeText(DonoPerfilActivity.this, "Não foi possível atualizar dados do servidor (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<BarModels.BarProfileResponse> call, Throwable t) {
                // Mantém os dados locais já exibidos em caso de falha de rede
                Toast.makeText(DonoPerfilActivity.this, "Sem conexão com a API: exibindo dados locais", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void atualizarCabecalho(String nomeEstabelecimento, String nomeDono) {
        tvNomePropriedade.setText(nomeEstabelecimento);
        String donoExibido = (nomeDono == null || nomeDono.isEmpty())
                ? Repositorio.texto(conta, "nome")
                : nomeDono;
        tvProprietarioNota.setText("Dono · " + donoExibido + " · ★ sem notas");
    }

    private void sincronizarContaLocal(String nomeBar, String cnpj, String endereco, String dono, String uuid) {
        try {
            conta.put("estabelecimento", nomeBar);
            conta.put("cnpj", cnpj);
            conta.put("endereco", endereco);
            if (dono != null && !dono.isEmpty()) {
                conta.put("nome", dono);
                conta.put("owner", dono);
            }
            if (uuid != null && !uuid.isEmpty()) {
                conta.put("apiUuid", uuid);
                if (Repositorio.texto(conta, "estabId").isEmpty()) {
                    conta.put("estabId", uuid);
                }
            }
            repo.atualizarConta(conta);
        } catch (JSONException ignored) {
        }
    }

    private void salvar() {
        String nome = edtNome.getText().toString().trim();
        String cnpj = edtCnpj.getText().toString().trim();
        String endereco = edtEndereco.getText().toString().trim();

        if (nome.isEmpty()) {
            edtNome.setError("Informe o nome do estabelecimento");
            edtNome.requestFocus();
            return;
        }
        if (endereco.isEmpty()) {
            edtEndereco.setError("Informe o endereço");
            edtEndereco.requestFocus();
            return;
        }

        api.updateMyBar(new BarModels.UpdateBarRequest(nome, cnpj, endereco))
                .enqueue(new Callback<BarModels.BarProfileResponse>() {
                    @Override
                    public void onResponse(
                            Call<BarModels.BarProfileResponse> call,
                            Response<BarModels.BarProfileResponse> response
                    ) {
                        if (response.isSuccessful() && response.body() != null) {
                            BarModels.Bar atualizado = response.body().bar;
                            String nomeFinal = (atualizado != null && atualizado.name != null) ? atualizado.name : nome;
                            String cnpjFinal = (atualizado != null && atualizado.cnpj != null) ? atualizado.cnpj : cnpj;
                            String endFinal = (atualizado != null && atualizado.address != null) ? atualizado.address : endereco;
                            String donoFinal = (atualizado != null && atualizado.owner != null)
                                    ? atualizado.owner
                                    : Repositorio.texto(conta, "nome");

                            sincronizarContaLocal(
                                    nomeFinal,
                                    cnpjFinal,
                                    endFinal,
                                    donoFinal,
                                    atualizado != null ? atualizado.uuid : null
                            );
                            atualizarCabecalho(nomeFinal, donoFinal);
                            Toast.makeText(DonoPerfilActivity.this, "Perfil salvo na API", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(DonoPerfilActivity.this, "Erro ao salvar (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<BarModels.BarProfileResponse> call, Throwable t) {
                        Toast.makeText(DonoPerfilActivity.this, "Falha de rede ao salvar: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}