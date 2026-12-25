package com.toquetraduz.app.data

data class SampleTextItem(
    val id: String,
    val title: String,
    val languageCode: String,
    val subtitle: String,
    val text: String
)

object SampleDocuments {
    val ALL = listOf(
        SampleTextItem(
            id = "sample_en",
            title = "The Future of Learning",
            languageCode = "en",
            subtitle = "Artigo curto em inglês para testar toque em palavras",
            text = """
Reading in a foreign language becomes much easier when you can understand every single word instantly. Whenever you encounter an unfamiliar expression, simply tap it to hear the correct pronunciation and discover its meaning in context.

Scientists believe that combining visual memory with natural audio improves vocabulary retention significantly. Instead of memorizing isolated lists, reading real books, articles, and PDF documents helps your brain recognize patterns effortlessly.

Start tapping any word in this paragraph right now. Listen carefully to the rhythm of the sentence, compare the literal meaning with the context translation, and save your favorite words to review later.
            """.trimIndent()
        ),
        SampleTextItem(
            id = "sample_es",
            title = "El Viaje del Conocimiento",
            languageCode = "es",
            subtitle = "Texto em espanhol para praticar vocabulário e pronúncia",
            text = """
Cada idioma abre una ventana nueva hacia culturas fascinantes, música inolvidable e historias extraordinarias. Cuando escuchas la pronunciación correcta mientras lees un libro, tu comprensión avanza con mucha naturalidad.

No tengas miedo de detenerte en una palabra desconocida. Toca cualquier término para descubrir sus sinónimos, escuchar cómo suena y entender la oración completa sin perder el ritmo de la lectura.
            """.trimIndent()
        ),
        SampleTextItem(
            id = "sample_fr",
            title = "Un Matin à Paris",
            languageCode = "fr",
            subtitle = "Crônica em francês com áudio nativo",
            text = """
Le soleil se lève doucement sur les toits gris de la capitale. Dans une petite boulangerie au coin de la rue, l'odeur chaude des croissants attire déjà les voyageurs curieux et les voisins matinaux.

Apprendre une langue étrangère est comme découvrir un nouveau monde. Chaque mot que vous écoutez et comprenez vous rapproche un peu plus de cette magnifique culture.
            """.trimIndent()
        ),
        SampleTextItem(
            id = "sample_de",
            title = "Wissenschaft und Alltag",
            languageCode = "de",
            subtitle = "Exemplo em alemão para testar palavras compostas",
            text = """
Sprachen öffnen Türen zu neuen Gedanken und Freundschaften auf der ganzen Welt. Mit ein wenig Geduld und täglicher Übung kann jeder Mensch fremde Texte sicher verstehen.

Tippen Sie einfach auf ein beliebiges Wort, um die Übersetzung und die richtige Aussprache sofort zu hören. So wird das Lesen von Dokumenten zu einer angenehmen Erfahrung.
            """.trimIndent()
        ),
        SampleTextItem(
            id = "sample_it",
            title = "La Bellezza delle Parole",
            languageCode = "it",
            subtitle = "Texto em italiano sobre cultura e leitura",
            text = """
La lettura ad alta voce trasforma ogni pagina in una melodia piacevole. Ascoltare il suono autentico delle parole aiuta a ricordare meglio il significato e a parlare con maggiore sicurezza.

Esplora questo testo toccando ogni parola che desideri scoprire, oppure apri qualsiasi file PDF sul tuo telefono.
            """.trimIndent()
        ),
        SampleTextItem(
            id = "sample_ja",
            title = "新しい言葉を学ぶ旅",
            languageCode = "ja",
            subtitle = "Exemplo em japonês com romanização (romaji) e áudio",
            text = """
外国語を学ぶことは、新しい世界への扉を開く素晴らしい冒険です。毎日少しずつ本を読んだり、正しい発音を聞いたりすることで、自然に語彙が増えていきます。

気になる言葉をタップすると、意味と読み方、そして音声をすぐに確認できます。
            """.trimIndent()
        )
    )
}
