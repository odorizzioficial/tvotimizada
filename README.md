<p align="center">
  <img src="docs/banner.png" alt="TV Otimizada — instale apps e troque a tela inicial de qualquer Android TV direto do celular" width="100%">
</p>

<h1 align="center">📺 TV Otimizada</h1>

<p align="center">
  <b>Instale apps e troque a tela inicial de qualquer Android TV direto do celular.</b><br>
  Sem Termux, sem PC, sem comandos. Com backup automático e restaurar com um toque.
</p>

<p align="center">
  <a href="https://github.com/odorizzioficial/tvotimizada/releases/latest">
    <img src="https://img.shields.io/github/v/release/odorizzioficial/tvotimizada?style=for-the-badge&label=Baixar%20APK&color=22D3EE&labelColor=1E1B4B" alt="Baixar a última versão">
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-34D399?style=for-the-badge&labelColor=1E1B4B" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/licen%C3%A7a-MIT-A855F7?style=for-the-badge&labelColor=1E1B4B" alt="Licença MIT">
  <a href="https://www.youtube.com/@odorizzioficial">
    <img src="https://img.shields.io/badge/YouTube-@odorizzioficial-FF0000?style=for-the-badge&logo=youtube&logoColor=white&labelColor=1E1B4B" alt="Canal no YouTube">
  </a>
</p>

---

## ✨ O que ele faz

O TV Otimizada faz pelo celular tudo o que antes precisava de Termux ou computador com comandos `adb`, só que com botões.

### 📶 Conexão
- 🔍 **Acha a TV sozinho** na rede Wi-Fi, mostrando o nome dela
- 🔌 Conecta pela **porta 5555** (Depuração USB / de rede)
- 🔐 Conecta pela **Depuração sem fio com código** (Android 11+, como o Google TV Streamer): pareia uma vez e depois conecta sozinho
- 🔁 **Reconecta sozinho** se a TV dormir ou o Wi-Fi oscilar, e avisa em laranja quando precisar reconectar

### 📲 Instalar apps
- 📁 Escolha o **APK no celular** ou **cole o link**
- 🐙 Aceita até o **link normal de um projeto no GitHub**: o app acha o APK no último release sozinho
- 🧩 Instala **APK dividido** (`.apks`, `.xapk` e `.apkm`) e escolhe as partes certas para o processador da TV
- 🛠️ Corrige sozinho os erros mais comuns: **pouco espaço** e **verificação do Google** recusando o APK
- ⚡ **Libera o app em segundo plano** automaticamente (TCL, Xiaomi e outras marcas)
- ▶️ Botão **Abrir na TV** para conferir na hora

### 🏠 Trocar a tela inicial
- Funciona com **Aura, Free My TV, Projectivy, tvOS Launcher, FLauncher** e outros
- ✅ **Confere de verdade**: aperta o Home da TV e vê se abriu o launcher novo. Se não abriu, **desfaz tudo sozinho**
- 🧠 Resolve sozinho a tela **"Configurar Google TV"** que aparece em alguns modelos
- ↩️ **Voltar à tela inicial de fábrica** com um toque

### 🛡️ Backup e segurança
- 💾 **Backup automático da TV** antes de mexer em qualquer coisa: apps ativos e desativados, apps do sistema, tela inicial, perfis e configurações
- 📂 Cópia salva no celular em `Download/TV Otimizada Backup/<nome da TV>`
- ↩️ **Restaurar como estava**: mostra o que vai mudar e só aplica depois de você confirmar
- 🔒 **Nunca desativa** o que deixa a TV sem funcionar (Configurações, sistema, Wi-Fi)

### 🎨 E mais
- 💎 Visual **liquid glass**, que funciona no **toque** e no **controle da TV** (o app também roda direto na TV)
- 🌍 **Português, English e Español**, seguindo o idioma do aparelho ou escolhido em Configurações
- 🔄 **Atualizações dentro do app** pelo GitHub, com aviso laranja quando sai versão nova
- 🤖 Deu problema? **Copie ou envie o relatório para o Claude** com a TV, o IP e todos os comandos

---

## 📥 Como usar

1. **Na TV:** Configurações → Sistema → Sobre → clique várias vezes em **Versão do Android TV** até virar desenvolvedor.
2. Em **Opções do desenvolvedor**, ligue a **Depuração USB** (ou a **Depuração sem fio**, se for o que a TV tiver).
3. **No app:** toque em **Procurar TV** → **Conectar** → na TV, marque **Sempre permitir** e toque em **OK**.
4. **Instale** o APK que quiser e, se for um launcher, toque em **Usar como tela inicial**.

> O celular e a TV precisam estar no **mesmo Wi-Fi**. Redes de visitante e algumas redes de prédio ou empresa bloqueiam a conexão entre aparelhos.

---

## 📱 Compatibilidade

| | |
|---|---|
| **Celular** | Android **8.0 ou mais novo**, de qualquer marca |
| **TVs e aparelhos** | **Android TV** e **Google TV**: Sony, TCL, Xiaomi, Philips, Hisense (modelos Android), Chromecast com Google TV, Google TV Streamer, NVIDIA Shield e outros |
| **Fire TV (Amazon)** | Instala apps normalmente. A Amazon não deixa trocar a tela inicial |
| **Não funciona** | **Samsung (Tizen)** e **LG (webOS)**, porque não são Android. Se tiverem um **Chromecast** ou **Fire TV Stick** ligado, o app funciona com ele |

---

## 🔒 Privacidade

- **Sem conta, sem anúncios, sem rastreamento.** O app não coleta nem envia seus dados.
- Tudo acontece na **sua rede de casa**, direto entre o celular e a TV. Nada passa por servidor.
- A internet só é usada para **baixar os APKs que você escolher** e **procurar atualizações do app** no GitHub.
- Os backups ficam **só no seu celular**.
- O relatório só sai do celular quando **você** toca em **Copiar** ou **Enviar para o Claude**.

---

## 💜 Créditos

- **[dadb](https://github.com/mobile-dev-inc/dadb)** (Apache 2.0): ADB pela porta 5555
- **[libadb-android](https://github.com/MuntashirAkon/libadb-android)** (Apache 2.0): pareamento e Depuração sem fio
- **[TidyTV](https://github.com/jolan94/tidytv)** (MIT): ideias de segurança para trocar a tela inicial

<p align="center">
  Feito com 💜 por <a href="https://www.youtube.com/@odorizzioficial"><b>@odorizzioficial</b></a> · grátis e open source (MIT)
</p>
