# 📺 TV Otimizada

Instale apps e troque a tela inicial de **qualquer Android TV** direto do celular, sem Termux e sem PC.

O app faz sozinho tudo o que antes era feito com comandos `adb` no Termux:

| Antes (Termux) | Agora (TV Otimizada) |
|---|---|
| `pkg upgrade` + `pkg install android-tools` | nada: o ADB já vem dentro do app |
| descobrir o IP da TV | botão **Procurar TV** (acha as TVs com depuração ligada no Wi-Fi) |
| `adb connect IP:5555` | botão **Conectar** |
| `adb install app.apk` / `adb install-multiple` | **Escolher APK** (.apk, .apks, .xapk ou .apkm, ou colar o link) → **Instalar na TV** |
| `cmd package query-activities ... HOME` | lista das telas iniciais da TV |
| `pm disable-user --user 0 com.google.android.apps.tv.launcherx` | **Usar como tela inicial** |
| `pm enable ...` | **Voltar tela original** ou **Restaurar como estava** (backup) |

## ✨ Recursos

- Visual *liquid glass* (vidro translúcido), funciona com toque e com o controle da TV.
- Em **português, inglês e espanhol**: o idioma segue o do aparelho (outros idiomas abrem em inglês). Os textos ficam em `app/src/main/res/values*/strings.xml`.
- Roda no celular **e também direto na TV** (aparece na tela inicial da TV).
- Busca automática da TV na rede ou IP manual (porta 5555 por padrão).
- **Backup geral automático**: na primeira conexão com cada TV, antes de mudar qualquer coisa, o app salva como ela está — apps instalados, ativos e desativados, apps do sistema, tela inicial padrão e todas as configurações (`settings global/secure/system`). Se o backup falhar, o app não mexe na TV.
- **Restaurar como estava**: compara a TV com o backup, mostra o que vai mudar e só aplica depois da confirmação. Reativa o que foi desativado, reinstala apps do sistema removidos (`pm uninstall --user 0`, como fazem os otimizadores), desativa de novo o que já estava desativado, volta a tela inicial padrão e as configurações que launchers costumam alterar (acessibilidade, teclado, protetor de tela, animações, desligamento de tela). Opcional: desinstalar os apps instalados depois do backup.
- Backup em arquivo: **Exportar** e **Importar** (`.json`), para guardar ou usar em outro celular. O backup é ligado à TV (Android ID), não ao IP.
- **Troca de tela inicial segura** (mesma ordem usada pelo TidyTV, testada em centenas de modelos): abre o launcher novo antes de mudar algo, define o Home (no Android 10 a 13 também pelo papel de tela inicial), desativa a tela de fábrica, e confere de verdade apertando Home. Se não cair no launcher novo, desfaz tudo sozinho.
- **Proteções**: nunca desativa a tela "Configurar Google TV" se ela guardar o Wi-Fi da TV ou se a TV não terminou a configuração; nunca mexe em apps persistentes do sistema, nas Configurações, nem no launcher de placas CVTE (que já travou TVs JVC).
- **Instalação que se corrige sozinha**: sem espaço → limpa o cache dos apps e tenta de novo; verificação do Google recusando o APK → desliga só durante a instalação e religa.
- **Busca mostra o nome da TV** (anúncio do Google Cast) e acha também as TVs com "Depuração sem fio" (porta de conexão e de pareamento).
- **Conexão estável**: se a conexão com a TV cair (TV dormiu, Wi-Fi oscilou), o app refaz sozinho com a mesma chave (a TV não pergunta de novo). A cada 20 s ele confere a TV; se não der para reconectar, aparece um aviso laranja no topo com o botão **Reconectar**.
- Cada backup também é salvo no celular em `Download/TV Otimizada Backup/<nome da TV>/`.
- **Libera em segundo plano automaticamente** todo app instalado (e o launcher escolhido): início automático de fábrica (`AUTO_START`/`APP_AUTO_START`, usado por TCL, Xiaomi e outras), restrição de segundo plano do Android, economia de bateria (Doze) e grupo de espera. Cada TV aceita só parte disso; o resto é ignorado.
- Aceita até o link normal do projeto no GitHub (ex.: `https://github.com/simbasjungles/free-my-tv`): o app procura sozinho o APK no último release e escolhe o do processador da TV.
- Instala qualquer APK: arquivo do celular ou link direto (`https://.../app.apk`), inclusive **APK dividido** (`.apks`, `.xapk`, `.apkm`) — manda só as partes do processador da TV e copia o OBB do `.xapk`.
- Reconhece as telas iniciais de fábrica: Google TV (`launcherx`), Android TV (`tvlauncher`), Android TV antiga (`leanbacklauncher`), Fire TV e PatchWall.
- Confere sozinho para onde o botão Home vai depois da troca: se em algum Google TV ele cair na tela "Configurar Google TV" (`setupwraith`), o app desativa essa tela também (e o restaurar reativa).
- **Voltar tela original**: atalho que reativa só as telas iniciais de fábrica.
- Reiniciar a TV pelo app.
- "Comandos executados": mostra os comandos ADB equivalentes (bom para os vídeos), com **Copiar** e **Enviar para o Claude**: monta um relatório com o app, o celular, a TV (modelo, Android, IP), o backup e todos os comandos, e abre o app do Claude pronto para pedir ajuda.
- Apps que viram administradores do dispositivo (como o Aura) e não podem ser desinstalados pelo ADB: o app tenta remover a permissão e, se não der, explica como remover pelo próprio app.
- **Atualização dentro do app**: ao abrir, ele procura uma versão nova nos *releases* deste repositório e instala com um toque.

### ⚙️ Configurações (engrenagem no canto superior direito)

- **Idioma**: automático (o do aparelho), Português (Brasil), English ou Español.
- **Atualizações**: versão instalada e botão **Procurar atualização**. O app também procura sozinho ao abrir e mostra um aviso laranja na tela inicial quando tem versão nova.
- **Sobre**: o que o app faz, canal no YouTube, projeto no GitHub, licença e, ao tocar, **Privacidade e segurança** (o que o app faz e não faz com seus dados, como revogar a chave ADB na TV e para que serve cada permissão).

Cada item é um menu que abre ao tocar.

## 📲 Como usar

1. Na TV: **Configurações → Sistema → Sobre**, clique várias vezes em **Versão do Android TV** até virar desenvolvedor.
2. Em **Opções do desenvolvedor**, ligue a **Depuração USB** (e a **Depuração de rede/ADB**, se existir).
3. No app: **Procurar TV** (ou digite o IP) → **Conectar** → na TV, marque **Sempre permitir** e toque em **OK**.
4. **Escolher APK** → **Instalar na TV**.
5. Em **Trocar a tela inicial**, toque em **Usar como tela inicial** no launcher novo.

> Na Fire TV (Amazon), as versões novas bloqueiam desativar a tela inicial. A instalação de APK funciona normalmente.
> **Depuração sem fio (com código)**: TVs e aparelhos que só têm essa opção (Android 11+, como o Google TV Streamer) também funcionam. Na TV: Opções do desenvolvedor → Depuração sem fio → Parear dispositivo com código de pareamento; no app: "Minha TV só tem Depuração sem fio", digite o código e a porta. O pareamento é feito uma vez; depois o app conecta sozinho (e acha a porta nova quando ela muda).
>
> Samsung (Tizen) e LG (webOS) não são Android; se tiverem um Chromecast ou Fire TV Stick ligado, o app funciona com ele.

## 🛠️ Compilar

- Abra no Android Studio e rode, ou
- deixe o GitHub Actions compilar: a cada push na `main`, o workflow **Android Build** gera o APK de debug em **Actions → (execução) → Artifacts**.

Stack: Kotlin, Jetpack Compose, Material 3, Gradle Kotlin DSL, [dadb](https://github.com/mobile-dev-inc/dadb) (ADB pela porta 5555) e [libadb-android](https://github.com/MuntashirAkon/libadb-android) (pareamento e Depuração sem fio, via JitPack), com BouncyCastle e Conscrypt.

## 🚀 Lançar uma atualização (aparece sozinha no app)

O app compara a versão dele com o **último release** deste repositório. Para o Android aceitar a atualização, todas as versões precisam ser assinadas **com a mesma chave**.

### Uma vez só: criar a chave e colocar nos Secrets

```bash
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias tvotimizada
```

Guarde o `release.jks` e as senhas num lugar seguro (sem eles não dá para lançar atualização). Depois, converta para base64:

- Linux/macOS: `base64 -w0 release.jks` (no macOS: `base64 -i release.jks`)
- Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks"))`

No GitHub: **Settings → Secrets and variables → Actions → New repository secret**:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | o texto base64 do `release.jks` |
| `KEYSTORE_PASSWORD` | senha do keystore |
| `KEY_ALIAS` | `tvotimizada` (ou o alias que você usou) |
| `KEY_PASSWORD` | senha da chave |

### A cada versão nova

1. Em `app/build.gradle.kts`, aumente `versionCode` (ex.: 1 → 2) e `versionName` (ex.: `1.0.0` → `1.0.1`).
2. Faça o commit e crie a tag com o mesmo número:
   ```bash
   git commit -am "Versão 1.0.1"
   git tag v1.0.1
   git push && git push --tags
   ```
3. O workflow **Publicar versão** compila o APK assinado e cria o release `v1.0.1` com o `TVOtimizada-release.apk`.
4. Quem tem o app instalado vê **"Nova versão 1.0.1 disponível"** ao abrir e atualiza com um toque.

> Instale no seu celular o APK **de release** (o do primeiro release), não o de debug: o de debug tem outra assinatura e não aceita a atualização por cima.

## 📄 Licença

MIT. ADB via [dadb](https://github.com/mobile-dev-inc/dadb) (Apache 2.0) e [libadb-android](https://github.com/MuntashirAkon/libadb-android) (usada sob Apache 2.0). Ideias de segurança da troca de tela inicial vindas do [TidyTV](https://github.com/jolan94/tidytv) (MIT).
