package com.example.tocai;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.example.tocai.server.api.ApiClient;
import com.example.tocai.server.api.ApiService;
import com.example.tocai.server.models.BarModels;
import com.example.tocai.server.models.ClientModels;
import com.example.tocai.server.models.SingerModels;
import com.example.tocai.server.token.TokenManager;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONObject;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    // Componentes de Interface (UI)
    private MaterialButtonToggleGroup tabToggleGroup;
    private MaterialButtonToggleGroup userTypeToggleGroup;
    private EditText nameEditText;
    private EditText cpfEditText;
    private EditText establishmentEditText;
    private EditText cnpjEditText;
    private EditText addressEditText;
    private EditText emailEditText;
    private EditText passwordEditText;
    private Button actionButton;

    // Navegação e ViewPager
    private ViewPager2 viewPager;
    private View qrPageView;
    private View loginPageView;
    private View dotIndicatorOne;
    private View dotIndicatorTwo;

    // Dados e Estado
    private Repositorio repository;
    private boolean shouldReturnToBar = false;

    // Launcher responsável por receber o resultado da leitura do QR Code
    private final ActivityResultLauncher<ScanOptions> qrCodeLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    openBarFromQr(result.getContents());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = new Repositorio(this);

        // Se já houver sessão ativa, redireciona o usuário diretamente para sua tela inicial
        JSONObject loggedAccount = repository.contaLogada();
        if (loggedAccount != null && navigateToHome(Repositorio.texto(loggedAccount, "tipo"))) {
            return;
        }

        setContentView(R.layout.activity_main);
        Janela.ajustar(this);

        shouldReturnToBar = getIntent().getBooleanExtra("retornar", false);

        setupViewPager();
        bindViews();
        setupListeners();
        setInitialUiState();
    }

    // =========================================================================
    // 1. INICIALIZAÇÃO DE VIEWS E LISTENERS
    // =========================================================================

    /**
     * Busca uma View nas páginas do ViewPager ou, em último caso, na raiz da Activity.
     */
    @SuppressWarnings("unchecked")
    private <T extends View> T findViewInPages(int id) {
        View view = null;
        if (loginPageView != null) view = loginPageView.findViewById(id);
        if (view == null && qrPageView != null) view = qrPageView.findViewById(id);
        if (view == null) view = findViewById(id);
        return (T) view;
    }

    /**
     * Vincula os elementos do layout às variáveis da classe.
     */
    private void bindViews() {
        tabToggleGroup = findViewInPages(R.id.toggleAba);
        userTypeToggleGroup = findViewInPages(R.id.toggleTipo);
        nameEditText = findViewInPages(R.id.etNome);
        cpfEditText = findViewInPages(R.id.etCpf);
        establishmentEditText = findViewInPages(R.id.etEstabelecimento);
        cnpjEditText = findViewInPages(R.id.etCnpj);
        addressEditText = findViewInPages(R.id.etEndereco);
        emailEditText = findViewInPages(R.id.etEmail);
        passwordEditText = findViewInPages(R.id.etSenha);
        actionButton = findViewInPages(R.id.btnAcao);
    }

    /**
     * Configura os eventos de clique e seleção dos botões.
     */
    private void setupListeners() {
        tabToggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) updateFormVisibility();
        });

        userTypeToggleGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) updateFormVisibility();
        });

        actionButton.setOnClickListener(v -> {
            if (isRegisterMode()) {
                handleRegistration();
            } else {
                handleLogin();
            }
        });

        findViewInPages(R.id.btnLerQr).setOnClickListener(v -> startQrScanner());
    }

    /**
     * Define a seleção padrão das abas ao abrir a tela.
     */
    private void setInitialUiState() {
        tabToggleGroup.check(R.id.btnEntrar);
        userTypeToggleGroup.check(R.id.btnCliente);
    }

    // =========================================================================
    // 2. CONFIGURAÇÃO DO VIEWPAGER (QR CODE <-> LOGIN/CADASTRO)
    // =========================================================================

    /**
     * Configura as duas páginas deslizáveis, indicadores visuais e comportamento do botão Voltar.
     */
    private void setupViewPager() {
        viewPager = findViewById(R.id.pager);
        dotIndicatorOne = findViewById(R.id.ponto1);
        dotIndicatorTwo = findViewById(R.id.ponto2);

        LayoutInflater inflater = LayoutInflater.from(this);
        qrPageView = inflater.inflate(R.layout.pagina_qr, viewPager, false);
        loginPageView = inflater.inflate(R.layout.pagina_login, viewPager, false);

        qrPageView.findViewById(R.id.btnSairAppQr).setOnClickListener(v -> finishAffinity());
        loginPageView.findViewById(R.id.btnSairAppLogin).setOnClickListener(v -> finishAffinity());

        viewPager.setAdapter(new PagesAdapter(new View[]{qrPageView, loginPageView}));
        viewPager.setOffscreenPageLimit(1);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updatePageIndicators(position);
                hideKeyboard();
            }
        });

        // Se veio da tela do bar para fazer login, abre diretamente na aba de autenticação
        if (shouldReturnToBar) {
            viewPager.setCurrentItem(1, false);
        }

        setupBackNavigation();
    }

    /**
     * Atualiza as bolinhas indicadoras de página conforme o deslize.
     */
    private void updatePageIndicators(int position) {
        dotIndicatorOne.setBackgroundResource(position == 0 ? R.drawable.bg_ponto_on : R.drawable.bg_ponto_off);
        dotIndicatorTwo.setBackgroundResource(position == 1 ? R.drawable.bg_ponto_on : R.drawable.bg_ponto_off);
    }

    /**
     * Intercepta o botão Voltar do sistema para retornar à página do QR Code antes de fechar o app.
     */
    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (viewPager.getCurrentItem() != 0 && !shouldReturnToBar) {
                    viewPager.setCurrentItem(0, true);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    /**
     * Oculta o teclado virtual caso esteja aberto na tela.
     */
    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        View currentFocus = getCurrentFocus();
        if (imm != null && currentFocus != null) {
            imm.hideSoftInputFromWindow(currentFocus.getWindowToken(), 0);
        }
    }

    // =========================================================================
    // 3. LEITURA DE QR CODE E REDIRECIONAMENTO DO BAR
    // =========================================================================

    /**
     * Inicia a câmera configurada para leitura de QR Code.
     */
    private void startQrScanner() {
        ScanOptions options = new ScanOptions();
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        options.setPrompt("Aponte a câmera para o QR Code do bar");
        options.setBeepEnabled(false);
        options.setOrientationLocked(false);
        options.setCaptureActivity(LeitorQrActivity.class);
        qrCodeLauncher.launch(options);
    }

    /**
     * Valida o conteúdo lido do QR Code e abre a tela do estabelecimento.
     */
    private void openBarFromQr(String content) {
        Uri uri = (content == null) ? null : Uri.parse(content.trim());

        boolean isValidUri = uri != null
                && "tocai".equals(uri.getScheme())
                && "bar".equals(uri.getHost())
                && uri.getLastPathSegment() != null;

        if (!isValidUri) {
            showToast("Esse QR Code não é de um estabelecimento do Tocaí", Toast.LENGTH_LONG);
            return;
        }

        Intent intent = new Intent(this, ClienteEstabelecimentoActivity.class);
        intent.setData(uri);
        startActivity(intent);
    }

    // =========================================================================
    // 4. CONTROLE DE FORMULÁRIO E VALIDAÇÕES
    // =========================================================================

    private boolean isRegisterMode() {
        return tabToggleGroup.getCheckedButtonId() == R.id.btnCriar;
    }

    private String getSelectedUserType() {
        int checkedId = userTypeToggleGroup.getCheckedButtonId();
        if (checkedId == R.id.btnMusico) return Repositorio.TIPO_MUSICO;
        if (checkedId == R.id.btnDono) return Repositorio.TIPO_DONO;
        return Repositorio.TIPO_CLIENTE;
    }

    private void setViewVisibility(View view, boolean isVisible) {
        view.setVisibility(isVisible ? View.VISIBLE : View.GONE);
    }

    /**
     * Alterna os campos visíveis com base no modo (Entrar/Criar) e tipo de perfil.
     */
    private void updateFormVisibility() {
        boolean isCreatingAccount = isRegisterMode();
        int selectedTypeId = userTypeToggleGroup.getCheckedButtonId();
        boolean isOwner = selectedTypeId == R.id.btnDono;

        setViewVisibility(userTypeToggleGroup, isCreatingAccount);
        setViewVisibility(nameEditText, isCreatingAccount);
        setViewVisibility(cpfEditText, isCreatingAccount && !isOwner);
        setViewVisibility(establishmentEditText, isCreatingAccount && isOwner);
        setViewVisibility(cnpjEditText, isCreatingAccount && isOwner);
        setViewVisibility(addressEditText, isCreatingAccount && isOwner);

        nameEditText.setHint(selectedTypeId == R.id.btnMusico ? "Nome artístico" : "Seu nome");
        actionButton.setText(isCreatingAccount ? "Criar conta" : "Entrar");
    }

    private String getTextValue(EditText editText) {
        return editText.getText().toString().trim();
    }

    /**
     * Verifica se um campo está vazio; se estiver, exibe erro e foca nele.
     */
    private boolean isFieldEmpty(EditText editText, String errorMessage) {
        if (getTextValue(editText).isEmpty()) {
            editText.setError(errorMessage);
            editText.requestFocus();
            return true;
        }
        return false;
    }

    /**
     * Valida formato do e-mail e tamanho mínimo da senha.
     */
    private boolean validateCredentials() {
        String email = getTextValue(emailEditText);
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailEditText.setError("Digite um e-mail válido");
            emailEditText.requestFocus();
            return false;
        }

        if (getTextValue(passwordEditText).length() < 6) {
            passwordEditText.setError("A senha precisa ter ao menos 6 caracteres");
            passwordEditText.requestFocus();
            return false;
        }
        return true;
    }

    // =========================================================================
    // 5. COMUNICAÇÃO COM API (CADASTRO E LOGIN)
    // =========================================================================

    /**
     * Valida os campos de cadastro e direciona para o registro de Músico ou Estabelecimento.
     */
    private void handleRegistration() {
        String selectedType = getSelectedUserType();
        boolean isOwner = Repositorio.TIPO_DONO.equals(selectedType);
        boolean isClient = Repositorio.TIPO_CLIENTE.equals(selectedType);

        if (isFieldEmpty(nameEditText, "Informe o nome")) return;

        if (isOwner) {
            if (isFieldEmpty(establishmentEditText, "Informe o nome do estabelecimento")) return;
            if (isFieldEmpty(addressEditText, "Informe o endereço")) return;
        }

        if (!validateCredentials()) return;

        ApiService apiService = ApiClient.getService(this);

        if (isOwner) {
            registerBarOwner(apiService);
        } else if (isClient) {
            registerClient(apiService);
        } else {
            registerSinger(apiService);
        }
    }

    /**
     * Envia requisição de cadastro de Cliente para a API e realiza login automático.
     */
    private void registerClient(ApiService apiService) {
        String email = getTextValue(emailEditText).toLowerCase();
        String fallbackName = getTextValue(nameEditText);

        ClientModels.RegisterClientRequest request = new ClientModels.RegisterClientRequest(
                fallbackName,
                getTextValue(cpfEditText),
                email,
                getTextValue(passwordEditText)
        );

        apiService.registerClient(request).enqueue(new Callback<ClientModels.ClientAuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<ClientModels.ClientAuthResponse> call,
                                   @NonNull Response<ClientModels.ClientAuthResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().token != null) {
                    TokenManager tokenManager = new TokenManager(MainActivity.this);
                    tokenManager.saveToken(response.body().token);

                    String name = (response.body().client != null && response.body().client.name != null)
                            ? response.body().client.name : fallbackName;
                    String uuid = (response.body().client != null && response.body().client.uuid != null)
                            ? response.body().client.uuid : "";

                    repository.salvarSessaoApi(email, name, Repositorio.TIPO_CLIENTE, uuid);
                    showToast("Conta criada com sucesso!", Toast.LENGTH_SHORT);
                    navigateToHome(Repositorio.TIPO_CLIENTE);
                } else {
                    showToast("Falha no cadastro: " + response.code(), Toast.LENGTH_SHORT);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ClientModels.ClientAuthResponse> call, @NonNull Throwable t) {
                showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
            }
        });
    }
    private void handleRegistrationOLD() {
        boolean isOwner = Repositorio.TIPO_DONO.equals(getSelectedUserType());

        if (isFieldEmpty(nameEditText, "Informe o nome")) return;

        if (isOwner) {
            if (isFieldEmpty(establishmentEditText, "Informe o nome do estabelecimento")) return;
            if (isFieldEmpty(addressEditText, "Informe o endereço")) return;
        }

        if (!validateCredentials()) return;

        ApiService apiService = ApiClient.getService(this);

        if (isOwner) {
            registerBarOwner(apiService);
        } else {
            registerSinger(apiService);
        }
    }

    /**
     * Envia requisição de cadastro de Músico/Cantor para a API.
     */
    private void registerSinger(ApiService apiService) {
        SingerModels.RegisterSingerRequest request = new SingerModels.RegisterSingerRequest(
                getTextValue(nameEditText),
                getTextValue(cpfEditText),
                "-",
                getTextValue(emailEditText).toLowerCase(),
                getTextValue(passwordEditText)
        );

        apiService.registerSinger(request).enqueue(new Callback<SingerModels.AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<SingerModels.AuthResponse> call,
                                   @NonNull Response<SingerModels.AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().token != null) {
                    TokenManager tokenManager = new TokenManager(MainActivity.this);
                    tokenManager.saveToken(response.body().token);

                    String name = (response.body().singer != null && response.body().singer.name != null)
                            ? response.body().singer.name : getTextValue(nameEditText);
                    String uuid = (response.body().singer != null) ? response.body().singer.uuid : "";

                    repository.salvarSessaoApi(getTextValue(emailEditText).toLowerCase(), name, Repositorio.TIPO_MUSICO, uuid);
                    showToast("Cadastro realizado: " + name, Toast.LENGTH_SHORT);
                    navigateToHome(Repositorio.TIPO_MUSICO);
                } else {
                    showToast("Falha no cadastro: " + response.code(), Toast.LENGTH_SHORT);
                }
            }

            @Override
            public void onFailure(@NonNull Call<SingerModels.AuthResponse> call, @NonNull Throwable t) {
                showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
            }
        });
    }

    /**
     * Envia requisição de cadastro de Dono/Estabelecimento para a API.
     */
    private void registerBarOwner(ApiService apiService) {
        // TODO: Implementar captura real de latitude e longitude
        BarModels.RegisterBarRequest request = new BarModels.RegisterBarRequest(
                getTextValue(establishmentEditText),
                getTextValue(nameEditText),
                getTextValue(cnpjEditText),
                getTextValue(addressEditText),
                0,
                0,
                getTextValue(passwordEditText),
                getTextValue(emailEditText).toLowerCase()
        );

        apiService.registerBar(request).enqueue(new Callback<BarModels.BarLoginResponse>() {
            @Override
            public void onResponse(@NonNull Call<BarModels.BarLoginResponse> call,
                                   @NonNull Response<BarModels.BarLoginResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().token != null) {
                    TokenManager tokenManager = new TokenManager(MainActivity.this);
                    tokenManager.saveToken(response.body().token);

                    String name = (response.body().bar != null && response.body().bar.name != null)
                            ? response.body().bar.name : getTextValue(establishmentEditText);
                    String uuid = (response.body().bar != null) ? response.body().bar.uuid : "";

                    repository.salvarSessaoApi(getTextValue(emailEditText).toLowerCase(), name, Repositorio.TIPO_DONO, uuid);
                    showToast("Bar registrado com sucesso!", Toast.LENGTH_SHORT);
                    navigateToHome(Repositorio.TIPO_DONO);
                } else {
                    showToast("Falha no cadastro: " + response.message(), Toast.LENGTH_SHORT);
                }
            }

            @Override
            public void onFailure(@NonNull Call<BarModels.BarLoginResponse> call, @NonNull Throwable t) {
                showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
            }
        });
    }

    /**
     * Valida credenciais e inicia o fluxo de login conforme o tipo de conta selecionado.
     */
    private void handleLogin() {
        if (!validateCredentials()) return;

        String email = getTextValue(emailEditText).toLowerCase();
        String password = getTextValue(passwordEditText);

        ApiService apiService = ApiClient.getService(this);
        TokenManager tokenManager = new TokenManager(this);

        apiService.login(new SingerModels.LoginRequest(email, password))
                .enqueue(new Callback<BarModels.UnifiedAuthResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<BarModels.UnifiedAuthResponse> call,
                                           @NonNull Response<BarModels.UnifiedAuthResponse> response) {
                        if (!response.isSuccessful() || response.body() == null || response.body().token == null) {
                            showToast("E-mail ou senha incorretos", Toast.LENGTH_SHORT);
                            return;
                        }

                        BarModels.UnifiedAuthResponse auth = response.body();
                        tokenManager.saveToken(auth.token);

                        if ("bar".equals(auth.role)) {
                            String name = (auth.bar != null && auth.bar.name != null) ? auth.bar.name : email;
                            String uuid = (auth.bar != null && auth.bar.uuid != null) ? auth.bar.uuid : "";
                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_DONO, uuid);
                            navigateToHome(Repositorio.TIPO_DONO);
                        } else if ("client".equals(auth.role)) {
                            String name = (auth.client != null && auth.client.name != null) ? auth.client.name : email;
                            String uuid = (auth.client != null && auth.client.uuid != null) ? auth.client.uuid : "";
                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_CLIENTE, uuid);
                            navigateToHome(Repositorio.TIPO_CLIENTE);
                        } else {
                            String name = (auth.singer != null && auth.singer.name != null) ? auth.singer.name : email;
                            String uuid = (auth.singer != null && auth.singer.uuid != null) ? auth.singer.uuid : "";
                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_MUSICO, uuid);
                            navigateToHome(Repositorio.TIPO_MUSICO);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<BarModels.UnifiedAuthResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
                    }
                });
    }
    private void handleLoginOLD() {
        if (!validateCredentials()) return;

        String email = getTextValue(emailEditText).toLowerCase();
        String password = getTextValue(passwordEditText);

        ApiService apiService = ApiClient.getService(this);
        TokenManager tokenManager = new TokenManager(this);

        apiService.login(new SingerModels.LoginRequest(email, password))
                .enqueue(new Callback<BarModels.UnifiedAuthResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<BarModels.UnifiedAuthResponse> call,
                                           @NonNull Response<BarModels.UnifiedAuthResponse> response) {
                        if (!response.isSuccessful() || response.body() == null || response.body().token == null) {
                            showToast("E-mail ou senha incorretos", Toast.LENGTH_SHORT);
                            return;
                        }

                        BarModels.UnifiedAuthResponse auth = response.body();
                        tokenManager.saveToken(auth.token);

                        if ("bar".equals(auth.role)) {
                            String name = (auth.bar != null && auth.bar.name != null) ? auth.bar.name : email;
                            String uuid = (auth.bar != null) ? auth.bar.uuid : "";

                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_DONO, uuid);
                            navigateToHome(Repositorio.TIPO_DONO);
                        } else {
                            String name = (auth.singer != null && auth.singer.name != null) ? auth.singer.name : email;
                            String uuid = (auth.singer != null) ? auth.singer.uuid : "";

                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_MUSICO, uuid);
                            navigateToHome(Repositorio.TIPO_MUSICO);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<BarModels.UnifiedAuthResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
                    }
                });
    }
    /**
     * Autentica o dono do bar, salva o token e redireciona para a área administrativa.
     */
    private void loginAsBarOwner(ApiService apiService, TokenManager tokenManager, String email, String password) {
        apiService.loginBar(new BarModels.LoginBarRequest(email, password))
                .enqueue(new Callback<BarModels.BarLoginResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<BarModels.BarLoginResponse> call,
                                           @NonNull Response<BarModels.BarLoginResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().token != null) {
                            tokenManager.saveToken(response.body().token);

                            String name = (response.body().bar != null && response.body().bar.name != null)
                                    ? response.body().bar.name : email;
                            String uuid = (response.body().bar != null) ? response.body().bar.uuid : "";

                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_DONO, uuid);
                            navigateToHome(Repositorio.TIPO_DONO);
                        } else {
                            showToast("E-mail ou senha incorretos", Toast.LENGTH_SHORT);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<BarModels.BarLoginResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
                    }
                });
    }

    /**
     * Autentica o músico, salva o token e redireciona para sua agenda.
     */
    private void loginAsSinger(ApiService apiService, TokenManager tokenManager, String email, String password) {
        apiService.loginSinger(new SingerModels.LoginRequest(email, password))
                .enqueue(new Callback<SingerModels.AuthResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<SingerModels.AuthResponse> call,
                                           @NonNull Response<SingerModels.AuthResponse> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().token != null) {
                            tokenManager.saveToken(response.body().token);

                            String name = (response.body().singer != null && response.body().singer.name != null)
                                    ? response.body().singer.name : email;
                            String uuid = (response.body().singer != null) ? response.body().singer.uuid : "";

                            repository.salvarSessaoApi(email, name, Repositorio.TIPO_MUSICO, uuid);
                            navigateToHome(Repositorio.TIPO_MUSICO);
                        } else {
                            showToast("E-mail ou senha incorretos", Toast.LENGTH_SHORT);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<SingerModels.AuthResponse> call, @NonNull Throwable t) {
                        showToast("Erro de rede: " + t.getMessage(), Toast.LENGTH_SHORT);
                    }
                });
    }

    /**
     * Método legado de login local (mantido como backup).
     */
    @SuppressWarnings("unused")
    private void handleLegacyLocalLogin() {
        if (!validateCredentials()) return;

        JSONObject account = repository.validarLogin(
                getTextValue(emailEditText).toLowerCase(),
                getTextValue(passwordEditText)
        );

        if (account == null) {
            showToast("E-mail ou senha incorretos", Toast.LENGTH_SHORT);
            return;
        }

        repository.iniciarSessao(Repositorio.texto(account, "email"));
        navigateToHome(Repositorio.texto(account, "tipo"));
    }

    // =========================================================================
    // 6. NAVEGAÇÃO E UTILITÁRIOS
    // =========================================================================

    /**
     * Redireciona o usuário para a tela principal correspondente ao seu perfil.
     */
    private boolean navigateToHome(String userType) {
        // Caso o login tenha sido disparado pela tela do bar, apenas encerra e retorna
        if (getIntent().getBooleanExtra("retornar", false)) {
            finish();
            return true;
        }

        if (Repositorio.TIPO_DONO.equals(userType)) {
            Repositorio.ir(this, DonoApresentacoesActivity.class);
            return true;
        }

        if (Repositorio.TIPO_MUSICO.equals(userType)) {
            Repositorio.ir(this, MusicoAgendaActivity.class);
            return true;
        }

        // Perfil padrão (Cliente)
        Repositorio.ir(this, ClientePerfilActivity.class);
        return true;
    }

    private void showToast(String message, int duration) {
        Toast.makeText(this, message, duration).show();
    }

    // =========================================================================
    // ADAPTER INTERNO DO VIEWPAGER
    // =========================================================================

    private static class PagesAdapter extends RecyclerView.Adapter<PagesAdapter.PageViewHolder> {
        private final View[] pages;

        PagesAdapter(View[] pages) {
            this.pages = pages;
        }

        @Override
        public int getItemViewType(int position) {
            return position;
        }

        @NonNull
        @Override
        public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new PageViewHolder(pages[viewType]);
        }

        @Override
        public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
            // As views já foram infladas previamente
        }

        @Override
        public int getItemCount() {
            return pages.length;
        }

        static class PageViewHolder extends RecyclerView.ViewHolder {
            PageViewHolder(@NonNull View itemView) {
                super(itemView);
            }
        }
    }
}