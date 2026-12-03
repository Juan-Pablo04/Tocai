# 🎵 Tocaí

> **A música do bar, na palma da mão.**  
> Transformando pedidos de música ao vivo em uma experiência organizada, interativa e participativa.

---

## 📋 Sobre o Projeto

O **Tocaí** é um aplicativo desenvolvido para conectar **clientes**, **músicos** e **estabelecimentos** durante apresentações de música ao vivo. O sistema organiza a fila de pedidos musicais, permitindo que o público interaja dando *hype* nas músicas que mais deseja ouvir, enquanto oferece controle total da apresentação para o estabelecimento e o artista.

### Perfis Conectados
* **🎧 Cliente:** Encontra o show via QR Code, consulta a apresentação e a fila, solicita músicas e dá *hype* nos pedidos de outros usuários.
* **🎸 Músico:** Mantém seu perfil artístico e repertório, acompanha sua agenda de shows e interage com a fila de pedidos do público.
* **🏢 Estabelecimento:** Cadastra e agenda apresentações, define o modo de operação (Livre ou Repertório), configura limites de *hype* e controla o início e o encerramento dos shows.

---

## 🔄 Como Funciona (Fluxo da Experiência)

1. **Acesso:** O cliente lê o QR Code disponibilizado no estabelecimento.
2. **Consulta:** Visualiza os detalhes do show em andamento, o músico e o modo da apresentação.
3. **Pedido:** Busca e solicita uma música para tocar.
4. **Interação:** Outros clientes presentes podem dar *hype* na música solicitada para priorizá-la.
5. **Atendimento *(Em desenvolvimento)*:** O músico visualiza a fila, canta ou recusa os pedidos e atualiza o status em tempo real.

---

## 🚀 O que já foi construído

### Área do Cliente
* **Acesso e Descoberta:** Cadastro, login, acesso como convidado, leitura de QR Code, verificação de presença por código e consulta ao show ativo.
* **Músicas e Interação:** Busca integrada com a API do **Deezer**, solicitação de músicas, visualização da fila, sistema de *hype* com limites e prevenção de duplicidade, e cancelamento da própria solicitação.
* **Perfil:** Edição de dados do usuário.

### Área do Músico
* Cadastro, login e edição do perfil artístico.
* Consulta à agenda de próximas apresentações e histórico.
* Gestão de repertório (cadastro manual, inclusão e remoção de músicas).

### Área do Estabelecimento (Dono)
* Cadastro e edição dos dados do estabelecimento.
* Criação de apresentações vinculando músico, data e horário.
* Configuração de regras do show: **Modo Livre** ou **Modo Repertório** e limite de *hypes* por usuário.
* Controle de status da apresentação (iniciar e encerrar) e geração/compartilhamento de QR Code.

---

## 🛠️ Stack Tecnológica e Arquitetura

* **Aplicativo Mobile:** Android Nativo desenvolvido em **Java** com layouts em **XML**.
* **Comunicação e APIs:** Consumo de API REST própria utilizando **Retrofit**, com autenticação baseada em token.
* **Integração Externa:** API do **Deezer** para pesquisa de faixas e artistas.
* **Persistência Local:** Gerenciamento de sessão e cache local leve via **SharedPreferences**.

---

## 🗺️ Roadmap e Próximos Passos

O projeto possui uma base funcional sólida. As próximas entregas estão divididas em duas frentes principais para fechar o ciclo completo da experiência:

### Prioridade 1 — Fechamento do Fluxo Musical
- [ ] Tela de gerenciamento de fila para o músico.
- [ ] Ações do artista para marcar solicitação como **cantada** ou **recusada**.
- [ ] Atualização automática da fila em tempo real.
- [ ] Histórico completo de atendimento de pedidos.

### Prioridade 2 — Melhorias e Complementos
- [ ] Edição e exclusão de apresentações agendadas pelo estabelecimento.
- [ ] Busca e ordenação de estabelecimentos próximos.
- [ ] Validação completa via GPS no cadastro e confirmação de presença.
- [ ] Importação de repertório via Deezer e funcionalidade de cópia de repertório.
- [ ] Sistema de avaliações mútuas (Cliente ↔ Músico ↔ Estabelecimento).
- [ ] Histórico pessoal do cliente e suporte a modo offline aprimorado.

---

## 📄 Licença

Este projeto está em desenvolvimento. Consulte os mantenedores do repositório para mais informações sobre direitos de uso e contribuição.