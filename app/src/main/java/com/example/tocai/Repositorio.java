package com.example.tocai;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

public class Repositorio {

    public static final String TIPO_CLIENTE = "cliente";
    public static final String TIPO_MUSICO = "musico";
    public static final String TIPO_DONO = "dono";

    public static final String STATUS_AGENDADA = "Agendada";
    public static final String STATUS_ANDAMENTO = "Em andamento";
    public static final String STATUS_ENCERRADA = "Encerrada";

    private static final String PREFS = "tocai";
    private static final String CHAVE_CONTAS = "contas";
    private static final String CHAVE_APRESENTACOES = "apresentacoes";
    private static final String CHAVE_SESSAO = "sessao";
    private static final String CHAVE_PEDIDOS = "pedidos";
    private static final String CHAVE_CONVIDADO = "convidado";
    private static final String PREFIXO_PRESENCA = "presenca_";
    private static final long VALIDADE_PRESENCA_MS = 6L * 60 * 60 * 1000;

    public static final int HYPE_OK = 0;
    public static final int HYPE_JA_DADO = 1;
    public static final int HYPE_SEM_SALDO = 2;
    public static final int HYPE_INEXISTENTE = 3;
    public static final int HYPE_SEM_LOGIN = 4;

    private final SharedPreferences sp;

    public Repositorio(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private JSONArray ler(String chave) {
        try {
            return new JSONArray(sp.getString(chave, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void gravar(String chave, JSONArray array) {
        sp.edit().putString(chave, array.toString()).apply();
    }

    private static String hash(String texto) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(texto.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return texto;
        }
    }

    public static String texto(JSONObject obj, String chave) {
        return obj == null ? "" : obj.optString(chave, "");
    }

    public JSONObject buscarConta(String email) {
        JSONArray contas = ler(CHAVE_CONTAS);
        for (int i = 0; i < contas.length(); i++) {
            JSONObject c = contas.optJSONObject(i);
            if (c != null && email.equalsIgnoreCase(c.optString("email"))) return c;
        }
        return null;
    }

    public boolean criarConta(JSONObject conta, String senha) {
        String email = texto(conta, "email");
        if (buscarConta(email) != null) return false;
        try {
            conta.put("senha", hash(senha));
        } catch (JSONException e) {
            return false;
        }
        JSONArray contas = ler(CHAVE_CONTAS);
        contas.put(conta);
        gravar(CHAVE_CONTAS, contas);
        return true;
    }

    public void atualizarConta(JSONObject conta) {
        JSONArray contas = ler(CHAVE_CONTAS);
        for (int i = 0; i < contas.length(); i++) {
            JSONObject c = contas.optJSONObject(i);
            if (c != null && texto(conta, "email").equalsIgnoreCase(c.optString("email"))) {
                try {
                    contas.put(i, conta);
                } catch (JSONException ignored) {
                }
                break;
            }
        }
        gravar(CHAVE_CONTAS, contas);
    }

    public JSONObject validarLogin(String email, String senha) {
        JSONObject conta = buscarConta(email);
        if (conta != null && hash(senha).equals(conta.optString("senha"))) return conta;
        return null;
    }

    public void iniciarSessao(String email) {
        sp.edit().putString(CHAVE_SESSAO, email).apply();
    }

    public void encerrarSessao() {
        sp.edit().remove(CHAVE_SESSAO).apply();
    }

    public JSONObject contaLogada() {
        String email = sp.getString(CHAVE_SESSAO, null);
        return email == null ? null : buscarConta(email);
    }

    public List<JSONObject> musicos() {
        List<JSONObject> lista = new ArrayList<>();
        JSONArray contas = ler(CHAVE_CONTAS);
        for (int i = 0; i < contas.length(); i++) {
            JSONObject c = contas.optJSONObject(i);
            if (c != null && TIPO_MUSICO.equals(c.optString("tipo"))) lista.add(c);
        }
        return lista;
    }

    public void adicionarApresentacao(JSONObject apresentacao) {
        try {
            apresentacao.put("id", UUID.randomUUID().toString());
            apresentacao.put("status", STATUS_AGENDADA);
        } catch (JSONException ignored) {
        }
        JSONArray todas = ler(CHAVE_APRESENTACOES);
        todas.put(apresentacao);
        gravar(CHAVE_APRESENTACOES, todas);
    }

    public List<JSONObject> apresentacoesPor(String campo, String email) {
        List<JSONObject> lista = new ArrayList<>();
        JSONArray todas = ler(CHAVE_APRESENTACOES);
        for (int i = todas.length() - 1; i >= 0; i--) {
            JSONObject a = todas.optJSONObject(i);
            if (a != null && email.equalsIgnoreCase(a.optString(campo))) lista.add(a);
        }
        return lista;
    }

    private static long chaveInicio(JSONObject a) {
        long ms = a.optLong("inicioMillis", 0);
        return ms == 0 ? Long.MAX_VALUE : ms;
    }

    private List<JSONObject> comStatus(String campo, String email, String status) {
        List<JSONObject> lista = new ArrayList<>();
        for (JSONObject a : apresentacoesPor(campo, email)) {
            if (status.equals(a.optString("status"))) lista.add(a);
        }
        return lista;
    }

    private List<JSONObject> agendadasOrdenadas(String campo, String email) {
        List<JSONObject> lista = comStatus(campo, email, STATUS_AGENDADA);
        Collections.sort(lista, (x, y) -> Long.compare(chaveInicio(x), chaveInicio(y)));
        return lista;
    }

    public List<JSONObject> destaque(String campo, String email) {
        List<JSONObject> lista = comStatus(campo, email, STATUS_ANDAMENTO);
        if (lista.isEmpty()) {
            List<JSONObject> agendadas = agendadasOrdenadas(campo, email);
            if (!agendadas.isEmpty()) lista.add(agendadas.get(0));
        }
        return lista;
    }

    public List<JSONObject> proximas(String campo, String email) {
        List<JSONObject> agendadas = agendadasOrdenadas(campo, email);
        if (comStatus(campo, email, STATUS_ANDAMENTO).isEmpty() && !agendadas.isEmpty()) {
            agendadas.remove(0);
        }
        return agendadas;
    }

    public List<JSONObject> encerradas(String campo, String email) {
        return comStatus(campo, email, STATUS_ENCERRADA);
    }

    public void atualizarStatus(String id, String status) {
        JSONArray todas = ler(CHAVE_APRESENTACOES);
        for (int i = 0; i < todas.length(); i++) {
            JSONObject a = todas.optJSONObject(i);
            if (a != null && id.equals(a.optString("id"))) {
                try {
                    a.put("status", status);
                } catch (JSONException ignored) {
                }
                break;
            }
        }
        gravar(CHAVE_APRESENTACOES, todas);
    }

    public String idEstabelecimento(JSONObject conta) {
        String id = texto(conta, "estabId");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            try {
                conta.put("estabId", id);
            } catch (JSONException ignored) {
            }
            atualizarConta(conta);
        }
        return id;
    }

    public JSONObject buscarPorEstabId(String estabId) {
        JSONArray contas = ler(CHAVE_CONTAS);
        for (int i = 0; i < contas.length(); i++) {
            JSONObject c = contas.optJSONObject(i);
            if (c != null && TIPO_DONO.equals(c.optString("tipo"))
                    && estabId.equals(c.optString("estabId"))) {
                return c;
            }
        }
        return null;
    }

    public JSONObject apresentacaoEmAndamento(String donoEmail) {
        for (JSONObject a : apresentacoesPor("donoEmail", donoEmail)) {
            if (STATUS_ANDAMENTO.equals(a.optString("status"))) return a;
        }
        return null;
    }

    public boolean codigoValido(String donoEmail, String codigo) {
        for (JSONObject a : apresentacoesPor("donoEmail", donoEmail)) {
            if (!STATUS_ENCERRADA.equals(a.optString("status"))
                    && codigo.equalsIgnoreCase(a.optString("codigo"))) {
                return true;
            }
        }
        return false;
    }

    // ---------- Cliente: identidade, presença e fila de músicas ----------

    /** E-mail da conta logada ou, para quem não tem conta, um id anônimo deste aparelho. */
    public String idCliente() {
        JSONObject conta = contaLogada();
        if (conta != null) return texto(conta, "email");
        String id = sp.getString(CHAVE_CONVIDADO, null);
        if (id == null) {
            id = "convidado-" + UUID.randomUUID().toString().substring(0, 8);
            sp.edit().putString(CHAVE_CONVIDADO, id).apply();
        }
        return id;
    }

    public String nomeCliente() {
        JSONObject conta = contaLogada();
        return conta == null ? "Convidado" : texto(conta, "nome");
    }

    public void confirmarPresenca(String estabId) {
        sp.edit().putLong(PREFIXO_PRESENCA + estabId, System.currentTimeMillis()).apply();
    }

    public boolean presencaConfirmada(String estabId) {
        long quando = sp.getLong(PREFIXO_PRESENCA + estabId, 0);
        return quando != 0 && System.currentTimeMillis() - quando < VALIDADE_PRESENCA_MS;
    }

    private static int hypesDoPedido(JSONObject p) {
        JSONArray h = p.optJSONArray("hypesDe");
        return h == null ? 0 : h.length();
    }

    public static int totalHypes(JSONObject pedido) {
        return hypesDoPedido(pedido);
    }

    public static boolean jaDeuHype(JSONObject pedido, String clienteId) {
        JSONArray h = pedido.optJSONArray("hypesDe");
        if (h == null) return false;
        for (int i = 0; i < h.length(); i++) {
            if (clienteId.equalsIgnoreCase(h.optString(i))) return true;
        }
        return false;
    }

    /** Fila da apresentação: mais hypes primeiro; em empate, quem pediu antes. */
    public List<JSONObject> fila(String apresentacaoId) {
        List<JSONObject> lista = new ArrayList<>();
        JSONArray todos = ler(CHAVE_PEDIDOS);
        for (int i = 0; i < todos.length(); i++) {
            JSONObject p = todos.optJSONObject(i);
            if (p != null && apresentacaoId.equals(p.optString("apresentacaoId"))) lista.add(p);
        }
        Collections.sort(lista, (x, y) -> {
            int porHype = Integer.compare(hypesDoPedido(y), hypesDoPedido(x));
            return porHype != 0 ? porHype
                    : Long.compare(x.optLong("criadoEm"), y.optLong("criadoEm"));
        });
        return lista;
    }

    public boolean musicaNaFila(String apresentacaoId, String titulo, String artista) {
        for (JSONObject p : fila(apresentacaoId)) {
            if (titulo.equalsIgnoreCase(p.optString("titulo"))
                    && artista.equalsIgnoreCase(p.optString("artista"))) {
                return true;
            }
        }
        return false;
    }

    public boolean adicionarPedido(String apresentacaoId, String titulo, String artista) {
        if (musicaNaFila(apresentacaoId, titulo, artista)) return false;
        JSONObject p = new JSONObject();
        try {
            p.put("id", UUID.randomUUID().toString());
            p.put("apresentacaoId", apresentacaoId);
            p.put("titulo", titulo);
            p.put("artista", artista);
            p.put("clienteId", idCliente());
            p.put("clienteNome", nomeCliente());
            p.put("criadoEm", System.currentTimeMillis());
            p.put("hypesDe", new JSONArray());
        } catch (JSONException e) {
            return false;
        }
        JSONArray todos = ler(CHAVE_PEDIDOS);
        todos.put(p);
        gravar(CHAVE_PEDIDOS, todos);
        return true;
    }

    /** Só o dono do pedido consegue cancelar. */
    public boolean cancelarPedido(String pedidoId) {
        String eu = idCliente();
        JSONArray todos = ler(CHAVE_PEDIDOS);
        JSONArray restantes = new JSONArray();
        boolean removeu = false;
        for (int i = 0; i < todos.length(); i++) {
            JSONObject p = todos.optJSONObject(i);
            if (p == null) continue;
            if (pedidoId.equals(p.optString("id")) && eu.equalsIgnoreCase(p.optString("clienteId"))) {
                removeu = true;
            } else {
                restantes.put(p);
            }
        }
        if (removeu) gravar(CHAVE_PEDIDOS, restantes);
        return removeu;
    }

    public int hypesUsados(String apresentacaoId, String clienteId) {
        int total = 0;
        for (JSONObject p : fila(apresentacaoId)) {
            if (jaDeuHype(p, clienteId)) total++;
        }
        return total;
    }

    /** Cada cliente dá no máximo 1 hype por pedido e no máximo {@code limite} por apresentação. */
    public int darHype(String apresentacaoId, String pedidoId, int limite) {
        if (contaLogada() == null) return HYPE_SEM_LOGIN;
        String eu = idCliente();
        JSONArray todos = ler(CHAVE_PEDIDOS);
        for (int i = 0; i < todos.length(); i++) {
            JSONObject p = todos.optJSONObject(i);
            if (p == null || !pedidoId.equals(p.optString("id"))) continue;
            if (jaDeuHype(p, eu)) return HYPE_JA_DADO;
            if (hypesUsados(apresentacaoId, eu) >= limite) return HYPE_SEM_SALDO;
            try {
                JSONArray h = p.optJSONArray("hypesDe");
                if (h == null) {
                    h = new JSONArray();
                    p.put("hypesDe", h);
                }
                h.put(eu);
            } catch (JSONException e) {
                return HYPE_INEXISTENTE;
            }
            gravar(CHAVE_PEDIDOS, todos);
            return HYPE_OK;
        }
        return HYPE_INEXISTENTE;
    }

    public static String gerarCodigo() {
        return String.format(Locale.US, "TC%04d", new Random().nextInt(10000));
    }

    public static void ir(Activity origem, Class<?> destino) {
        Intent intent = new Intent(origem, destino);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        origem.startActivity(intent);
        origem.finish();
    }

    public void sair(Activity origem) {
        encerrarSessao();
        Intent intent = new Intent(origem, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        origem.startActivity(intent);
        origem.finish();
    }

    public void salvarSessaoApi(String email, String nome, String tipo, String uuid) {
        JSONObject conta = buscarConta(email);
        if (conta == null) {
            conta = new JSONObject();
        }
        try {
            conta.put("email", email);
            conta.put("nome", nome);
            conta.put("tipo", tipo);
            if (uuid != null && !uuid.isEmpty()) {
                conta.put("apiUuid", uuid);
                if (TIPO_DONO.equals(tipo) && texto(conta, "estabId").isEmpty()) {
                    conta.put("estabId", uuid);
                }
            }
        } catch (JSONException ignored) {
        }

        if (buscarConta(email) == null) {
            JSONArray contas = ler(CHAVE_CONTAS);
            contas.put(conta);
            gravar(CHAVE_CONTAS, contas);
        } else {
            atualizarConta(conta);
        }

        iniciarSessao(email);
    }
}
