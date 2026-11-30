package com.example.tocai;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;


import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;
import com.example.tocai.server.models.SingerModels;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DonoApresentacoesActivity extends AppCompatActivity {

    private final SimpleDateFormat formatoData =
            new SimpleDateFormat("EEE, dd/MM · HH:mm", new Locale("pt", "BR"));
    private final SimpleDateFormat formatoIsoDate =
            new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private Repositorio repo;
    private ApiService api;
    private JSONObject conta;
    private List<JSONObject> musicos = new ArrayList<>();
    private final Map<String, SingerModels.Singer> cantoresPorNome = new HashMap<>();
    private ApresentacaoAdapter adapter;

    private AutoCompleteTextView edtMusico;
    private Spinner spModo;
    private EditText edtData, edtLimite, edtCodigo;
    private TextView tvVazia;
    private Button btnProximas;
    private long inicioMillis = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tela_dono1);
        Janela.ajustar(this);

        repo = new Repositorio(this);
        api = ApiClient.getService(this);
        conta = repo.contaLogada();
        if (conta == null) {
            repo.sair(this);
            return;
        }

        edtMusico = findViewById(R.id.edtMusico);
        spModo = findViewById(R.id.spModo);
        edtData = findViewById(R.id.edtDataHorario);
        edtLimite = findViewById(R.id.edtLimiteHypes);
        edtCodigo = findViewById(R.id.edtCodigo);
        tvVazia = findViewById(R.id.tvListaVazia);
        btnProximas = findViewById(R.id.btnProximas);

        RecyclerView rv = findViewById(R.id.rvApresentacoes);
        adapter = new ApresentacaoAdapter(false, repo, this::carregarLista);
        rv.setAdapter(adapter);

        ArrayAdapter<String> modos = new ArrayAdapter<>(this, R.layout.spinner_item,
                new String[]{"Livre: qualquer música", "Repertório: só as músicas do músico"});
        modos.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spModo.setAdapter(modos);

        edtCodigo.setText(Repositorio.gerarCodigo());

        edtData.setOnClickListener(v -> escolherData());
        findViewById(R.id.btnCriarApresentacao).setOnClickListener(v -> criarApresentacao());
        findViewById(R.id.btnHistorico).setOnClickListener(v ->
                startActivity(new Intent(this, HistoricoActivity.class)));
        btnProximas.setOnClickListener(v ->
                startActivity(new Intent(this, ProximasActivity.class)));
        findViewById(R.id.btnPerfil).setOnClickListener(v ->
                Repositorio.ir(this, DonoPerfilActivity.class));

        carregarMusicos();
        carregarLista();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter != null) carregarLista();
    }

    private void carregarMusicos() {
        musicos = repo.musicos();
        List<String> nomes = new ArrayList<>();
        for (JSONObject m : musicos) {
            String nome = Repositorio.texto(m, "nome");
            if (!nome.isEmpty()) nomes.add(nome);
        }
        edtMusico.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, nomes));

        api.listSingers().enqueue(new Callback<SingerModels.SingersListResponse>() {
            @Override
            public void onResponse(
                    Call<SingerModels.SingersListResponse> call,
                    Response<SingerModels.SingersListResponse> response
            ) {
                if (response.isSuccessful() && response.body() != null && response.body().singers != null) {
                    cantoresPorNome.clear();
                    List<String> nomesApi = new ArrayList<>();
                    for (SingerModels.Singer s : response.body().singers) {
                        if (s.name != null && !s.name.isEmpty()) {
                            cantoresPorNome.put(s.name.toLowerCase(Locale.ROOT), s);
                            nomesApi.add(s.name);
                        }
                    }
                    if (!nomesApi.isEmpty()) {
                        edtMusico.setAdapter(new ArrayAdapter<>(
                                DonoApresentacoesActivity.this,
                                android.R.layout.simple_dropdown_item_1line,
                                nomesApi
                        ));
                    }
                }
            }

            @Override
            public void onFailure(Call<SingerModels.SingersListResponse> call, Throwable t) {
                // Mantém lista local caso a API esteja offline
            }
        });
    }

    private void carregarLista() {
        String email = Repositorio.texto(conta, "email");

        // Renderiza imediatamente o que já está local
        renderizarListasLocais(email);

        // Atualiza com os shows vindos da API
        api.getShows(null, null).enqueue(new Callback<BarModels.ShowsListResponse>() {
            @Override
            public void onResponse(
                    Call<BarModels.ShowsListResponse> call,
                    Response<BarModels.ShowsListResponse> response
            ) {
                if (response.isSuccessful() && response.body() != null && response.body().shows != null) {
                    sincronizarShowsNaBaseLocal(email, response.body().shows);
                    renderizarListasLocais(email);
                } else if (response.code() == 401) {
                    Toast.makeText(DonoApresentacoesActivity.this, "Sessão expirada.", Toast.LENGTH_SHORT).show();
                    repo.sair(DonoApresentacoesActivity.this);
                }
            }

            @Override
            public void onFailure(Call<BarModels.ShowsListResponse> call, Throwable t) {
                // Mantém o que já foi exibido localmente
            }
        });
    }

    private void renderizarListasLocais(String email) {
        List<JSONObject> lista = repo.destaque("donoEmail", email);
        adapter.atualizar(lista);
        tvVazia.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);

        int proximas = repo.proximas("donoEmail", email).size();
        btnProximas.setVisibility(proximas > 0 ? View.VISIBLE : View.GONE);
        btnProximas.setText("Ver próximas apresentações (" + proximas + ")");
    }

    private void sincronizarShowsNaBaseLocal(String donoEmail, List<BarModels.BarShow> showsApi) {
        List<JSONObject> locais = repo.apresentacoesPor("donoEmail", donoEmail);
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
                    obj.put("donoEmail", donoEmail);
                    obj.put("estabelecimento", Repositorio.texto(conta, "estabelecimento"));
                    obj.put("musicoEmail", s.email != null ? s.email : "");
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

    private void escolherData() {
        Calendar hoje = Calendar.getInstance();
        DatePickerDialog dialogo = new DatePickerDialog(this,
                (view, ano, mes, dia) -> escolherHora(ano, mes, dia),
                hoje.get(Calendar.YEAR), hoje.get(Calendar.MONTH), hoje.get(Calendar.DAY_OF_MONTH));
        dialogo.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        dialogo.show();
    }

    private void escolherHora(int ano, int mes, int dia) {
        new TimePickerDialog(this, (view, hora, minuto) -> {
            Calendar escolhido = Calendar.getInstance();
            escolhido.set(ano, mes, dia, hora, minuto, 0);
            escolhido.set(Calendar.MILLISECOND, 0);
            if (escolhido.getTimeInMillis() < System.currentTimeMillis()) {
                Toast.makeText(this, "Escolha um horário que ainda não passou", Toast.LENGTH_SHORT).show();
                return;
            }
            inicioMillis = escolhido.getTimeInMillis();
            edtData.setText(formatoData.format(escolhido.getTime()));
            edtData.setError(null);
        }, 20, 0, true).show();
    }

    private void criarApresentacao() {
        String nomeMusico = edtMusico.getText().toString().trim();
        if (nomeMusico.isEmpty()) {
            edtMusico.setError("Informe o nome do músico");
            edtMusico.requestFocus();
            return;
        }

        if (inicioMillis == 0) {
            Toast.makeText(this, "Escolha a data e o horário", Toast.LENGTH_SHORT).show();
            edtData.setError("Escolha a data e o horário");
            return;
        }

        String codigo = edtCodigo.getText().toString().trim().toUpperCase(Locale.ROOT);
        if (codigo.isEmpty()) {
            edtCodigo.setError("Informe o código");
            edtCodigo.requestFocus();
            return;
        }

        int hypes = 2;
        String limite = edtLimite.getText().toString().trim();
        if (!limite.isEmpty()) {
            try {
                hypes = Integer.parseInt(limite);
            } catch (NumberFormatException e) {
                edtLimite.setError("Número inválido");
                edtLimite.requestFocus();
                return;
            }
        }

        SingerModels.Singer cantorApi = cantoresPorNome.get(nomeMusico.toLowerCase(Locale.ROOT));
        if (cantorApi == null || cantorApi.uuid == null || cantorApi.uuid.isEmpty()) {
            edtMusico.setError("Selecione um músico cadastrado na API");
            edtMusico.requestFocus();
            return;
        }

        String dataIso = formatoIsoDate.format(inicioMillis);
        String modo = spModo.getSelectedItemPosition() == 1 ? "repertorio" : "livre";

        BarModels.RegisterShowRequest req = new BarModels.RegisterShowRequest(
                cantorApi.uuid,
                dataIso,
                modo,
                String.valueOf(hypes),
                cantorApi.email != null ? cantorApi.email : "",
                codigo
        );

        String nomeFinal = cantorApi.name != null ? cantorApi.name : nomeMusico;
        String emailFinal = cantorApi.email != null ? cantorApi.email : "";
        String dataFormatada = edtData.getText().toString();
        long inicioSalvo = inicioMillis;
        int hypesSalvos = hypes;

        api.registerShow(req).enqueue(new Callback<BarModels.RegisterShowResponse>() {
            @Override
            public void onResponse(
                    Call<BarModels.RegisterShowResponse> call,
                    Response<BarModels.RegisterShowResponse> response
            ) {
                if (response.isSuccessful() && response.body() != null) {
                    JSONObject a = new JSONObject();
                    try {
                        if (response.body().show != null && response.body().show.uuid != null) {
                            a.put("apiUuid", response.body().show.uuid);
                        }
                        a.put("donoEmail", Repositorio.texto(conta, "email"));
                        a.put("estabelecimento", Repositorio.texto(conta, "estabelecimento"));
                        a.put("musicoEmail", emailFinal);
                        a.put("musicoNome", nomeFinal);
                        a.put("data", dataFormatada);
                        a.put("inicioMillis", inicioSalvo);
                        a.put("modo", modo);
                        a.put("hypes", hypesSalvos);
                        a.put("codigo", codigo);
                    } catch (JSONException ignored) {
                    }

                    repo.adicionarApresentacao(a);
                    Toast.makeText(DonoApresentacoesActivity.this, "Apresentação criada!", Toast.LENGTH_SHORT).show();

                    edtMusico.setText("");
                    edtData.setText("");
                    inicioMillis = 0;
                    edtLimite.setText("");
                    edtCodigo.setText(Repositorio.gerarCodigo());
                    carregarLista();
                } else {
                    Toast.makeText(DonoApresentacoesActivity.this, "Erro ao criar show (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<BarModels.RegisterShowResponse> call, Throwable t) {
                Toast.makeText(DonoApresentacoesActivity.this, "Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}