# 🚀 Como lançar uma atualização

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
