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

O TV Otimizada faz pelo celular tudo o que antes precisava de Termux ou computador com comandos `adb`, só que com botões. Você adiciona a TV uma vez e, depois, entra nela com um toque. Lá dentro, um **menu flutuante** leva às cinco partes do app:

### 🏠 Início
- 📺 **Sua TV em destaque**: nome, marca, modelo, Android e a **resolução de verdade da tela** (mostra **4K** mesmo quando os menus da TV são Full HD), com o **IP escondido** (toque no olho para ver)
- 📊 **Armazenamento, memória, processador e rede** atualizando ao vivo
- ⚡ **Fechar apps** abertos (libera memória) e **Limpar cache** (libera espaço): veja a lista, arraste um app para fechar ou limpe tudo de uma vez. Entram também os apps que vieram com a TV (Netflix, YouTube...), mas **nunca** o que a tela inicial usa por trás (as abas Filmes e Programas do Google TV continuam funcionando)
- 🧹 **Modo Limpar**: desliga anúncios, rastreamento e apps inúteis que vieram na TV, limpa o cache e fecha o que roda escondido. Usa listas **testadas em 570 modelos de TV**, já vem tudo marcado e você só desmarca o que usa

### 📱 Apps
- Todos os apps da TV, **inclusive os do sistema**, com busca e filtros
- **Instalar app** pelo APK do celular ou por link (até o link normal de um projeto no GitHub)
- **Abrir**, **parar**, **desinstalar** e **desativar/reativar**. Apps que a TV precisa ficam **protegidos** 🔒

### 🎮 Controle
- **Controle remoto completo e rápido** ⚡: as teclas chegam na hora (o app deixa um pequeno ajudante rodando na TV enquanto o controle está aberto, sem instalar nada)
- Segure as setas e o volume para repetir, como no controle de verdade
- 📡 Botão **CH**: abre a **TV ao vivo** (acha sozinho o app de canais da marca, como o da TCL). **Segure 3 segundos** para escolher outro app para ele
- 🧹 **Fechar apps** e **Limpar cache** num toque, mostrando quanto de memória e de espaço foi liberado
- ⌨️ **Digite na TV** com o teclado do celular
- ⭐ **Atalhos dos apps que você escolhe**, com o **mesmo nome que aparece na TV**. Configurações e Play Store ficam sempre

### 🎛️ Controle sem abrir o app
- **Bloco "Controle TV" na central de blocos** do celular: puxe a barra de cima, toque e o controle abre
- **Atalho "Controle TV" na tela inicial** do celular e botão **Controle** na notificação
- Abre **só o controle**, sem o resto do app, com **"Abrir o app"** no topo para ir ao app completo
- Como o app fica conectado em segundo plano, o controle já abre pronto. Se ele tiver sido fechado, reconecta sozinho na última TV

### 🎨 Layouts
- **Carrossel com a prévia** de cada tela inicial pronta (Aura TV, Flow Launcher, Aerial, Arc, Veil, GlassOS, FastHomeTV, GenTV, tvOS Launcher, Projectivy e outras)
- O layout do meio **flutua** devagar, e cada um tem um **botão de link** que abre o repositório do projeto
- Um toque **baixa, instala e já troca a tela**. Se o Home não abrir o layout novo, **desfaz tudo sozinho**
- Pode sair da aba durante a instalação: ao voltar, o carrossel está no layout que está instalando
- O botão **Atualizar** só aparece quando o layout em uso tem versão nova
- Layouts novos aparecem sozinhos (vêm de [`data/layouts.json`](data/layouts.json)), sem atualizar o app

### ↩️ Restaurar
- **Voltar à tela inicial de fábrica** com um toque. **Só depois** que a tela de fábrica volta e o Home abre ela, o app **desinstala os layouts que instalou**
- **Reativar** todos os apps que o app desativou
- **Backup automático** da TV antes de qualquer mudança, com **restaurar como estava**
- Telas iniciais instaladas, reiniciar a TV e o registro de tudo que o app fez

### 📶 Conexão
- 🔍 **Acha a TV sozinho** na rede Wi-Fi e **lembra das suas TVs**: ao abrir, já entra na última
- 🔌 Conecta pela **porta 5555** (Depuração USB / de rede) ou pela **Depuração sem fio com código** (Android 11+)
- 🔁 **Reconecta sozinho** se a TV dormir ou o Wi-Fi oscilar
- 📌 **Fica conectado em segundo plano** (notificação "Conectado à TV"), então o controle está pronto quando você volta

### 🛡️ Backup e segurança
- 💾 **Backup automático da TV** antes de mexer em qualquer coisa: apps ativos e desativados, apps do sistema, tela inicial, perfis e configurações
- 📂 Cópia salva no celular em `Download/TV Otimizada Backup/<nome da TV>`
- ↩️ **Restaurar como estava**: mostra o que vai mudar e só aplica depois de você confirmar
- 🔒 **Nunca desativa** o que deixa a TV sem funcionar (Configurações, sistema, Wi-Fi, controle, entradas HDMI)
- 🙅 **Nada é apagado** no Modo Limpar: os apps são só desativados e voltam com **Reativar apps desativados**

### 🔐 Permissões no começo
- Na primeira vez, uma tela mostra tudo para ativar, cada uma com o motivo: **notificações**, **rodar em segundo plano**, **instalar atualizações** e o **bloco do controle na central**
- Dá para voltar nela quando quiser em **Configurações → Permissões**

### ✨ E mais
- 💎 Visual **liquid glass**, que funciona no **toque** e no **controle da TV** (o app também roda direto na TV)
- 🌍 **Português, English e Español**, seguindo o idioma do aparelho ou escolhido em Configurações
- 🔄 **Atualizações dentro do app** pelo GitHub, com aviso laranja quando sai versão nova
- 🤖 Deu problema? **Copie ou envie o relatório para o Claude** com a TV, o IP e todos os comandos

---

## 📥 Como usar

1. **Na TV:** Configurações → Sistema → Sobre → clique várias vezes em **Versão do Android TV** até virar desenvolvedor.
2. Em **Opções do desenvolvedor**, ligue a **Depuração USB** (ou a **Depuração sem fio**, se for o que a TV tiver).
3. **No app:** toque em **Procurar TV** → **Conectar** → na TV, marque **Sempre permitir** e toque em **OK**.
4. Pronto, você está dentro da TV: use o **menu flutuante** para ir ao **Início**, **Apps**, **Controle**, **Layouts** ou **Restaurar**.
5. Quer o controle sempre à mão? Em **Configurações → Controle**, toque em **Adicionar bloco na central** ou **Criar atalho na tela inicial**.

> O celular e a TV precisam estar no **mesmo Wi-Fi**. Redes de visitante e algumas redes de prédio ou empresa bloqueiam a conexão entre aparelhos.

---

## 📱 Compatibilidade

| | |
|---|---|
| **Celular** | Android **8.0 ou mais novo**, de qualquer marca |
| **TVs e aparelhos** | **Android TV** e **Google TV**: Sony, TCL, Xiaomi, Philips, Hisense (modelos Android), Chromecast com Google TV, Google TV Streamer, NVIDIA Shield e outros |
| **Fire TV (Amazon)** | Instala apps e layouts normalmente (abra o layout pela lista de apps). A Amazon não deixa trocar a tela inicial. O volume depende do **HDMI-CEC** da TV |
| **Não funciona** | **Samsung (Tizen)** e **LG (webOS)**, porque não são Android. Se tiverem um **Chromecast** ou **Fire TV Stick** ligado, o app funciona com ele |

---

## 🔒 Privacidade

- **Sem conta, sem anúncios, sem rastreamento.** O app não coleta nem envia seus dados.
- Tudo acontece na **sua rede de casa**, direto entre o celular e a TV. Nada passa por servidor.
- A internet só é usada para **baixar os APKs e layouts que você escolher**, **ler a lista de layouts** e **procurar atualizações do app** no GitHub.
- Os backups ficam **só no seu celular**.
- O relatório só sai do celular quando **você** toca em **Copiar** ou **Enviar para o Claude**.

---

## 💜 Créditos

- **[dadb](https://github.com/mobile-dev-inc/dadb)** (Apache 2.0): ADB pela porta 5555
- **[libadb-android](https://github.com/MuntashirAkon/libadb-android)** (Apache 2.0): pareamento e Depuração sem fio
- **[cleanyourtv](https://github.com/Gathin23/cleanyourtv)** (MIT): as listas do Modo Limpar, cada uma testada numa TV de verdade
- **[TidyTV](https://github.com/jolan94/tidytv)** (MIT): regras de segurança da limpeza (apps protegidos, escolha da lista do modelo) e da troca de tela inicial
- **[Tellyscope](https://github.com/man15h/tellyscope)**: inspiração para o controle, a aba Apps e os números da TV (só as ideias, nenhum código)

<p align="center">
  Feito com 💜 por <a href="https://www.youtube.com/@odorizzioficial"><b>@odorizzioficial</b></a> · grátis e open source (MIT)
</p>
