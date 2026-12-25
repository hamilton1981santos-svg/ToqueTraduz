# ToqueTraduz

Aplicativo Android (Kotlin + Jetpack Compose + Material 3) para **traduzir com áudio textos em qualquer idioma**, especialmente **ao tocar em cada palavra**, seja em **PDF** ou em outros formatos de documento.

## Baixar o APK

Clique diretamente aqui pelo navegador do seu celular Android para baixar o APK (**68 MB**, Android 7.0+):

👉 **[Baixar ToqueTraduz.apk (v1.0.0)](https://github.com/hamilton1981santos-svg/ToqueTraduz/raw/download/ToqueTraduz.apk)**

### Como instalar
1. Baixe `ToqueTraduz.apk` no seu celular Android (Android 7.0+).
2. Abra o arquivo baixado.
3. Se o Android pedir, permita **Instalar apps desconhecidos** para o navegador ou gerenciador de arquivos.
4. Conclua a instalação e abra o **ToqueTraduz**.

## Funcionalidades

- **Toque em cada palavra com áudio:** destaque instantâneo da palavra tocada, tradução, pronúncia/romanização (quando disponível), sinônimos por classe gramatical e tradução + áudio da frase completa de contexto.
- **PDF com dois modos:**
  - *Visual PDF*: página original com zoom e **toque direto nas palavras sobre o PDF** (usando coordenadas extraídas pelo PDFBox-Android).
  - *Texto Interativo*: texto adaptável à tela com fonte ajustável e temas Claro, Sépia e Escuro.
  - **OCR integrado (ML Kit)** para PDFs escaneados e fotos/imagens.
- **Vários formatos:** `.pdf`, `.docx`, `.epub`, `.odt`, `.html`/`.htm`, `.rtf`, `.txt`/`.md`/`.csv`, imagens via OCR, texto colado e compartilhamento direto (`ACTION_SEND`/`ACTION_VIEW`) de outros apps.
- **55+ idiomas com detecção automática:** tradução online em cascata (cache SQLite → Google Translate `gtx` → MyMemory) e **modo offline com pacotes ML Kit** gerenciáveis em *Ajustes*.
- **Áudio híbrido:** sintetizador nativo (`TextToSpeech`) do Android com velocidade/tom ajustáveis e fallback automático para áudio online caso o celular não tenha a voz daquele idioma instalada.
- **Estudo e leitura:** leitura da página em voz alta com destaque por frase, Modo Frase (intervalo de palavras), tradução de página inteira, Vocabulário Salvo com busca e reprodução sequencial, e 6 textos de exemplo (EN, ES, FR, DE, IT, JA).

## Compilar localmente

Requisitos: JDK 17+, Gradle 8.8+, Android SDK 35.

```bash
gradle :app:assembleRelease
```

O APK assinado será gerado em `app/build/outputs/apk/release/app-release.apk`.
