Tocaí 🎤

Peça sua música, sem gritar.

Tocaí é um aplicativo Android que conecta clientes, músicos e donos de estabelecimentos durante apresentações ao vivo. O cliente escaneia o QR Code do bar, escolhe uma música do repertório do artista que está tocando e pode dar hype nos pedidos de outras pessoas. Assim, o pedido acontece pelo celular, sem precisar gritar nem interromper o show.

Sumário
Funcionalidades
Tecnologias
Estrutura do projeto
Requisitos
Como executar
Configuração da API
Deep link do QR Code
Permissões
Navegação e saída do app
Funcionalidades

O app tem três tipos de conta, cada um com seu próprio fluxo.

👤 Cliente
Ler o QR Code do estabelecimento direto da tela inicial, sem precisar de login.
Ver a apresentação em andamento e a fila de pedidos.
Verificar presença no bar.
Solicitar músicas do repertório do artista.
Dar hype nos pedidos de outros clientes.
Consultar o histórico de pedidos no estabelecimento.
Criar conta, entrar e editar o nome no perfil.
🎸 Músico
Cadastrar e editar o perfil: nome artístico, gêneros e descrição.
Gerenciar o repertório de músicas (adicionar e remover).
Consultar a agenda de apresentações.
🍺 Dono de estabelecimento
Cadastrar e editar o perfil do bar: nome, CNPJ e endereço.
Gerar e exibir o QR Code do estabelecimento.
Cadastrar e acompanhar as apresentações, alterando o status de cada uma.
Tecnologias
Item	Detalhe
Linguagem	Java 11
Plataforma	Android (minSdk 24, targetSdk 36)
Build	Gradle (Kotlin DSL) com Android Gradle Plugin 9.2.1
Interface	Views XML, Material Components, ConstraintLayout, ViewPager2
Rede	Retrofit 3 + Gson + OkHttp Logging Interceptor
QR Code	ZXing (zxing-android-embedded)
Estrutura do projeto
Toca_app/
├── app/
│   └── src/main/
│       ├── java/com/example/tocai/
│       │   ├── MainActivity.java                  # Tela inicial: QR Code + login/cadastro
│       │   ├── Cliente*Activity.java              # Fluxo do cliente (estabelecimento, solicitar, presença, perfil)
│       │   ├── Musico*Activity.java               # Fluxo do músico (perfil, repertório, agenda)
│       │   ├── Dono*Activity.java                 # Fluxo do dono (perfil, apresentações, QR)
│       │   ├── LeitorQrActivity.java              # Leitor de QR Code
│       │   ├── HistoricoActivity.java / ProximasActivity.java
│       │   ├── Repositorio.java                   # Sessão e dados locais da conta
│       │   └── server/
│       │       ├── api/    (ApiClient, ApiService)
│       │       ├── token/  (TokenManager, AuthInterceptor)
│       │       └── models/ (ClientModels, SingerModels, BarModels)
│       └── res/
│           ├── layout/     # Telas (pagina_*, tela_cliente*, tela_dono*, tela_musico*, item_*)
│           ├── drawable/   # Fundos, ícones e formas
│           └── values/     # Cores, temas e strings
├── gradle/
├── build.gradle.kts
└── settings.gradle.kts
Requisitos
Android Studio recente, com suporte ao AGP 9.x
JDK 11 ou superior
Android SDK com a plataforma API 36 instalada
Dispositivo ou emulador com Android 7.0 (API 24) ou superior
Conexão com a internet, porque o app depende da API
Como executar
Clone ou extraia o projeto.
Abra a pasta Toca_app no Android Studio.
Aguarde a sincronização do Gradle.
Selecione um emulador ou dispositivo físico.
Clique em Run ▶.

Também é possível gerar o APK de debug pelo terminal:

bash
./gradlew assembleDebug

O APK será gerado em app/build/outputs/apk/debug/.

O arquivo local.properties contém o caminho do Android SDK da máquina de quem criou o projeto. O Android Studio o recria automaticamente se necessário.

Configuração da API

A URL base fica em ApiClient.java:

java
// Emulador -> http://10.0.2.2:3000/ | Dispositivo físico -> http://SEU_IP:3000/
private static final String BASE_URL = "https://tocai-server.vercel.app/";

Para rodar contra um servidor local, troque o valor conforme o caso:

Cenário	URL base
Servidor em produção	https://tocai-server.vercel.app/
Emulador acessando o PC	http://10.0.2.2:3000/
Dispositivo físico na mesma rede	http://SEU_IP:3000/

Se usar HTTP (sem TLS) em um IP local, libere o endereço em res/xml/network_security_config.xml. Hoje o arquivo permite tráfego sem criptografia apenas para 192.168.0.6.

Principais grupos de endpoints
Grupo	Exemplos
auth	auth/login
bar	bar/register, bar/login, bar/me, bar/register-show, bar/shows
singer	singer/register, singer/login, singer/me, singer/me/repertoire, singer/me/shows
client	client/register, client/me, client/bar/{barUuid}/dashboard, client/show/{showUuid}/requests

A autenticação usa token, enviado automaticamente pelo AuthInterceptor. O token fica guardado pelo TokenManager.

Deep link do QR Code

O QR Code de cada estabelecimento usa o esquema:

tocai://bar/<id-do-bar>

O ClienteEstabelecimentoActivity está registrado para abrir esse link. Assim, ele abre tanto pelo leitor interno do app quanto por qualquer leitor externo. QR Codes de outros formatos são recusados com a mensagem de que não pertencem a um estabelecimento do Tocaí.

Permissões
Permissão	Uso
INTERNET	Comunicação com a API
CAMERA	Leitura do QR Code (a câmera não é obrigatória para instalar o app)
ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION	Verificação de presença no estabelecimento
Navegação e saída do app
A tela inicial tem duas páginas deslizáveis: Ler QR Code e Entrar/Criar conta. Em ambas há o botão Sair do app.
Os perfis de cliente, dono e músico têm dois botões:
Sair da conta: encerra a sessão e volta para a tela inicial.
Sair do app: fecha o aplicativo por completo.
O perfil do cliente não tem mais a seta de voltar no canto superior esquerdo.
Licença

Projeto de uso acadêmico/pessoal.
