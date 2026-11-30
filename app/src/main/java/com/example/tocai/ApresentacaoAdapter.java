package com.example.tocai;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;


import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ApresentacaoAdapter extends RecyclerView.Adapter<ApresentacaoAdapter.VH> {

    private final List<JSONObject> itens = new ArrayList<>();
    private final boolean modoMusico;
    private final Repositorio repo;
    private final Runnable aoMudar;
    private boolean somenteLeitura = false;
    private boolean ocultarCodigo = false;

    public ApresentacaoAdapter(boolean modoMusico, Repositorio repo, Runnable aoMudar) {
        this.modoMusico = modoMusico;
        this.repo = repo;
        this.aoMudar = aoMudar;
    }

    public void setSomenteLeitura(boolean valor) {
        somenteLeitura = valor;
    }

    public void setOcultarCodigo(boolean valor) {
        ocultarCodigo = valor;
    }

    public void atualizar(List<JSONObject> novos) {
        itens.clear();
        itens.addAll(novos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = modoMusico ? R.layout.tela_musico3 : R.layout.item_apresentacao;
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new VH(view, modoMusico);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        JSONObject a = itens.get(position);
        Context ctx = h.itemView.getContext();

        String status = Repositorio.texto(a, "status");
        String id = Repositorio.texto(a, "id");
        String apiUuid = Repositorio.texto(a, "apiUuid");

        h.titulo.setText(modoMusico
                ? Repositorio.texto(a, "estabelecimento")
                : Repositorio.texto(a, "musicoNome"));
        h.status.setText(status);
        h.status.setTextColor(corDoStatus(status));
        h.info.setText(montarInfo(a));

        View linhaBotoes = (View) h.principal.getParent();
        if (somenteLeitura) {
            linhaBotoes.setVisibility(View.GONE);
            return;
        }
        linhaBotoes.setVisibility(View.VISIBLE);
        h.principal.setVisibility(View.VISIBLE);
        h.secundario.setVisibility(View.VISIBLE);

        if (modoMusico) {
            if (Repositorio.STATUS_ANDAMENTO.equals(status)) {
                h.principal.setText("Abrir fila (0)");
                h.principal.setOnClickListener(v -> emBreve(ctx));
                h.secundario.setVisibility(View.GONE);
            } else if (Repositorio.STATUS_AGENDADA.equals(status)) {
                h.principal.setText("Detalhes");
                h.principal.setOnClickListener(v -> detalhes(ctx, a));
                h.secundario.setText("Repertório (" + totalRepertorio() + ")");
                h.secundario.setOnClickListener(v ->
                        ctx.startActivity(new Intent(ctx, MusicoRepertorioActivity.class)));
            } else {
                linhaBotoes.setVisibility(View.GONE);
            }
            return;
        }

        if (Repositorio.STATUS_AGENDADA.equals(status)) {
            h.secundario.setText("Detalhes");
            h.secundario.setOnClickListener(v -> detalhes(ctx, a));
            h.principal.setText("Iniciar");
            h.principal.setOnClickListener(v -> mudarStatus(ctx, id, apiUuid, Repositorio.STATUS_ANDAMENTO));
        } else if (Repositorio.STATUS_ANDAMENTO.equals(status)) {
            h.secundario.setVisibility(View.GONE);
            h.principal.setText("Encerrar");
            h.principal.setOnClickListener(v -> mudarStatus(ctx, id, apiUuid, Repositorio.STATUS_ENCERRADA));
        } else {
            linhaBotoes.setVisibility(View.GONE);
        }
    }

    private int totalRepertorio() {
        JSONObject conta = repo.contaLogada();
        JSONArray rep = conta == null ? null : conta.optJSONArray("repertorio");
        return rep == null ? 0 : rep.length();
    }

    private void mudarStatus(Context ctx, String id, String apiUuid, String novoStatus) {
        repo.atualizarStatus(id, novoStatus);
        aoMudar.run();

        if (apiUuid == null || apiUuid.isEmpty()) {
            return;
        }

        boolean isFinished = Repositorio.STATUS_ENCERRADA.equals(novoStatus);
        ApiService api = ApiClient.getService(ctx);

        api.updateShowStatus(apiUuid, new BarModels.UpdateShowStatusRequest(isFinished))
                .enqueue(new Callback<BarModels.ShowResponse>() {
                    @Override
                    public void onResponse(
                            Call<BarModels.ShowResponse> call,
                            Response<BarModels.ShowResponse> response
                    ) {
                        if (!response.isSuccessful()) {
                            Toast.makeText(
                                    ctx,
                                    "Status salvo localmente; falha ao sincronizar (" + response.code() + ")",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<BarModels.ShowResponse> call, Throwable t) {
                        Toast.makeText(
                                ctx,
                                "Sem conexão: status atualizado apenas localmente",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void emBreve(Context ctx) {
        Toast.makeText(ctx, "Em breve", Toast.LENGTH_SHORT).show();
    }

    private void detalhes(Context ctx, JSONObject a) {
        new AlertDialog.Builder(ctx)
                .setTitle("Detalhes")
                .setMessage(montarInfo(a).replace(" · ", "\n"))
                .setPositiveButton("Fechar", null)
                .show();
    }

    private String nomeDoModo(JSONObject a) {
        return "repertorio".equals(Repositorio.texto(a, "modo")) ? "Modo Repertório" : "Modo Livre";
    }

    private String montarInfo(JSONObject a) {
        StringBuilder sb = new StringBuilder();
        sb.append(Repositorio.texto(a, "data")).append(" · ").append(nomeDoModo(a));
        if (!modoMusico) {
            if (!ocultarCodigo) sb.append(" · Código ").append(Repositorio.texto(a, "codigo"));
            sb.append(" · Hype ").append(a.optInt("hypes", 2));
        }
        return sb.toString();
    }

    private int corDoStatus(String status) {
        if (Repositorio.STATUS_ANDAMENTO.equals(status)) return Color.parseColor("#4ADE80");
        if (Repositorio.STATUS_AGENDADA.equals(status)) return Color.parseColor("#FBBF24");
        return Color.parseColor("#FF4757");
    }

    @Override
    public int getItemCount() {
        return itens.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView titulo, status, info;
        final Button principal, secundario;

        VH(@NonNull View v, boolean modoMusico) {
            super(v);
            titulo = v.findViewById(modoMusico ? R.id.tvEstabelecimento : R.id.tvArtista);
            status = v.findViewById(R.id.tvStatus);
            info = v.findViewById(R.id.tvInfo);
            principal = v.findViewById(R.id.btnPrincipal);
            secundario = v.findViewById(R.id.btnSecundario);
        }
    }
}