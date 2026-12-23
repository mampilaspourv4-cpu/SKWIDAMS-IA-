package com.example.domain

data class GuidedFunction(
    val id: String,
    val title: String,
    val description: String,
    val recommendedModelId: String,
    val promptTemplate: String,
    val enableWebSearch: Boolean = false,
    val enableImageMode: Boolean = false,
    val openVoiceCall: Boolean = false
)

data class FunctionCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val functions: List<GuidedFunction>
)

object FeatureCatalog {
    val categories: List<FunctionCategory> = listOf(
        FunctionCategory(
            id = "images",
            title = "Images",
            subtitle = "Création visuelle et direction artistique",
            functions = listOf(
                GuidedFunction("img_create", "Créer", "Générer une image à partir d'un texte", "muse", "Crée une image de : [décris la scène, la lumière et l'ambiance]", enableImageMode = true),
                GuidedFunction("img_variants", "Variantes", "Décliner un concept visuel", "muse", "Propose une variante créative de : [décris le visuel de départ]", enableImageMode = true),
                GuidedFunction("img_style", "Style", "Appliquer une patte artistique précise", "muse", "Génère [sujet] dans un style [photo / illustration / minimaliste / affiche rétro]", enableImageMode = true),
                GuidedFunction("img_poster", "Affiche", "Concevoir une affiche événementielle", "muse", "Affiche moderne et épurée pour : [événement, ambiance, couleurs]", enableImageMode = true),
                GuidedFunction("img_avatar", "Avatar", "Créer un portrait ou avatar sobre", "muse", "Avatar minimaliste représentant : [description]", enableImageMode = true)
            )
        ),
        FunctionCategory(
            id = "code",
            title = "Code",
            subtitle = "Développement, correction et revue",
            functions = listOf(
                GuidedFunction("code_write", "Écrire", "Produire du code propre et structuré", "code", "Écris en [langage] une fonction ou classe qui : [besoin précis]"),
                GuidedFunction("code_fix", "Corriger", "Identifier et réparer un bug", "code", "Voici mon code et l'erreur rencontrée. Trouve la cause racine et corrige :\n[colle le code et l'erreur]"),
                GuidedFunction("code_explain", "Expliquer", "Comprendre un bout de code", "code", "Explique simplement étape par étape ce que fait ce code :\n[colle le code]"),
                GuidedFunction("code_convert", "Convertir", "Traduire d'un langage à un autre", "code", "Convertis ce code de [langage source] vers [langage cible] en gardant les bonnes pratiques :\n[colle le code]"),
                GuidedFunction("code_review", "Relire", "Audit qualité et sécurité", "code", "Relis ce code (bugs, sécurité, performance, lisibilité) :\n[colle le code]")
            )
        ),
        FunctionCategory(
            id = "web",
            title = "Recherche web",
            subtitle = "Actualités, vérifications et sources",
            functions = listOf(
                GuidedFunction("web_news", "Actualités", "Faire le point sur l'actualité", "scout", "Quelles sont les actualités marquantes sur : [sujet] ?", enableWebSearch = true),
                GuidedFunction("web_facts", "Faits", "Vérifier une information récente", "scout", "Vérifie cette information et donne tes sources : [affirmation]", enableWebSearch = true),
                GuidedFunction("web_compare", "Comparatifs", "Comparer des produits ou options", "scout", "Compare de manière factuelle : [option A] vs [option B]", enableWebSearch = true),
                GuidedFunction("web_sources", "Sources", "Trouver des références fiables", "scout", "Trouve des sources fiables et récentes sur : [thème]", enableWebSearch = true),
                GuidedFunction("web_summary", "Résumé de page", "Synthétiser un sujet ou lien", "scout", "Résume les points essentiels de : [sujet ou texte de la page]", enableWebSearch = true)
            )
        ),
        FunctionCategory(
            id = "writing",
            title = "Écriture",
            subtitle = "Rédaction, style et traduction",
            functions = listOf(
                GuidedFunction("write_draft", "Rédiger", "Écrire un texte clair et percutant", "muse", "Rédige un [article / message / texte] sur [sujet] avec un ton [professionnel / chaleureux / direct]."),
                GuidedFunction("write_fix", "Corriger", "Orthographe, grammaire et fluidité", "flash", "Corrige et améliore la fluidité de ce texte sans changer le sens :\n[colle ton texte]"),
                GuidedFunction("write_rephrase", "Reformuler", "Adapter le ton et le niveau", "muse", "Reformule ce texte pour qu'il soit plus [clair / convaincant / élégant] :\n[colle ton texte]"),
                GuidedFunction("write_translate", "Traduire", "Traduction naturelle et fidèle", "flash", "Traduis ce texte en [langue] de manière naturelle :\n[colle ton texte]"),
                GuidedFunction("write_summarize", "Résumer", "Condenser l'essentiel", "flash", "Résume ce texte en 5 points clés clairs :\n[colle ton texte]")
            )
        ),
        FunctionCategory(
            id = "video",
            title = "Contenu vidéo",
            subtitle = "Agent idées vidéo (modèle Muse)",
            functions = listOf(
                GuidedFunction(
                    id = "vid_idea_plan",
                    title = "Idée vers plan",
                    description = "Transforme une ligne d'idée en projet vidéo complet",
                    recommendedModelId = "muse",
                    promptTemplate = "Agent Idées Vidéo — À partir de cette idée en une ligne : « [écris ton idée] », construis un projet complet avec :\n1. Titre accrocheur\n2. Accroche (3 premières secondes)\n3. Scénario structuré\n4. Scènes numérotées (visuel + voix off)\n5. Légende et hashtags\n6. Prompts précis pour images et vidéo."
                ),
                GuidedFunction("vid_script", "Scénario", "Écrire un script rythmé", "muse", "Écris un scénario vidéo de [durée, ex : 60 s] sur : [sujet], avec accroche, développement et appel à l'action."),
                GuidedFunction("vid_scenes", "Scènes", "Découper plan par plan", "muse", "Découpe cette idée en scènes numérotées (plan, cadrage, texte à l'écran, voix off) : [idée]"),
                GuidedFunction("vid_titles", "Titres et hashtags", "Optimiser la découvrabilité", "muse", "Propose 10 titres percutants, une légende engageante et 10 hashtags pertinents pour : [sujet de la vidéo]"),
                GuidedFunction("vid_prompts", "Prompts image et vidéo", "Préparer les visuels de production", "muse", "Rédige des prompts détaillés pour générer les images clés et les plans vidéo de : [scène ou concept]")
            )
        ),
        FunctionCategory(
            id = "voice",
            title = "Voix",
            subtitle = "Appel vocal, dictée et oral",
            functions = listOf(
                GuidedFunction("voice_call", "Appel vocal", "Parler directement avec SKWIDAMS IA", "flash", "", openVoiceCall = true),
                GuidedFunction("voice_tts", "Lecture à voix haute", "Préparer un texte agréable à écouter", "flash", "Réécris ce texte pour qu'il soit naturel et fluide à l'oral :\n[colle ton texte]"),
                GuidedFunction("voice_dictation", "Dictée structurée", "Mettre au propre une note vocale", "flash", "Nettoie, ponctue et structure cette dictée brute en gardant mes idées :\n[colle ou dicte ton texte]"),
                GuidedFunction("voice_translate", "Traduction orale", "Phrases courtes prêtes à prononcer", "flash", "Donne-moi la phrase courte et naturelle en [langue] (avec prononciation) pour dire : [phrase]"),
                GuidedFunction("voice_short", "Réponses courtes à l'oral", "Mode concis pour la voiture ou la marche", "flash", "Réponds en 2 phrases maximum, prêtes à être lues à voix haute : [question]")
            )
        ),
        FunctionCategory(
            id = "study",
            title = "Études",
            subtitle = "Comprendre, mémoriser et réviser",
            functions = listOf(
                GuidedFunction("study_explain", "Expliquer", "Rendre un concept limpide", "abyss", "Explique-moi [concept] comme si je débutais, puis donne un exemple concret et une analogie."),
                GuidedFunction("study_quiz", "Quiz", "Tester tes connaissances", "flash", "Crée un quiz de 5 questions à choix multiples sur [sujet] avec correction détaillée à la fin."),
                GuidedFunction("study_cards", "Fiches", "Fiches de révision structurées", "muse", "Prépare 5 fiches de révision courtes (Notion / Définition / Exemple / Piège à éviter) sur : [chapitre]"),
                GuidedFunction("study_exercises", "Exercices", "S'entraîner avec corrigés", "abyss", "Propose 3 exercices progressifs (facile, moyen, difficile) sur [sujet] avec corrigés expliqués."),
                GuidedFunction("study_plan", "Plan de révision", "Organiser ton temps efficacement", "flash", "Crée un plan de révision réaliste sur [nombre de jours] jours pour préparer : [examen / sujet]")
            )
        ),
        FunctionCategory(
            id = "business",
            title = "Business",
            subtitle = "Communication pro et projets",
            functions = listOf(
                GuidedFunction("biz_email", "Emails", "Rédiger un email pro clair", "flash", "Rédige un email professionnel clair et poli pour : [destinataire et objectif]"),
                GuidedFunction("biz_cv", "CV", "Améliorer une expérience ou accroche", "muse", "Reformule ces expériences pour mon CV avec des verbes d'action et des résultats mesurables :\n[détails]"),
                GuidedFunction("biz_plan", "Plan d'affaires", "Structurer un projet viable", "abyss", "Aide-moi à structurer un plan d'affaires concret pour : [projet, cible, modèle économique]"),
                GuidedFunction("biz_social", "Posts réseaux", "Publier avec impact", "muse", "Écris 3 propositions de post court et engageant pour [LinkedIn / Instagram / X] sur : [sujet]"),
                GuidedFunction("biz_pitch", "Présentation de projet", "Pitch clair en 5 minutes", "muse", "Prépare une trame de présentation (problème, solution, valeur, plan, conclusion) pour : [projet]")
            )
        ),
        FunctionCategory(
            id = "analysis",
            title = "Analyse",
            subtitle = "Données, calculs et synthèses",
            functions = listOf(
                GuidedFunction("ana_docs", "Documents", "Analyser un long texte", "abyss", "Analyse ce document (idées fortes, contradictions, risques, points à retenir) :\n[colle le texte]"),
                GuidedFunction("ana_tables", "Tableaux", "Organiser des données en tableau", "abyss", "Transforme ces informations en tableau clair avec une synthèse des écarts :\n[données]"),
                GuidedFunction("ana_calc", "Calculs", "Vérifier un raisonnement chiffré", "abyss", "Résous et vérifie étape par étape ce calcul :\n[énoncé chiffré]"),
                GuidedFunction("ana_compare", "Comparaisons", "Peser le pour et le contre", "abyss", "Compare de manière objective avec critères et recommandation : [option A] vs [option B]"),
                GuidedFunction("ana_synth", "Synthèses", "Note de synthèse exécutive", "abyss", "Produis une synthèse claire (constat, enjeux, options, recommandation) sur :\n[sujet ou notes]")
            )
        ),
        FunctionCategory(
            id = "life",
            title = "Vie pratique",
            subtitle = "Recettes, voyages et décisions",
            functions = listOf(
                GuidedFunction("life_recipes", "Recettes", "Idée repas selon tes ingrédients", "flash", "Propose une recette simple et savoureuse avec : [ingrédients disponibles]"),
                GuidedFunction("life_travel", "Voyages", "Itinéraire sur mesure", "scout", "Propose un itinéraire équilibré de [durée] à [destination] pour un budget [modéré / confortable].", enableWebSearch = true),
                GuidedFunction("life_advice", "Conseils", "Aide pratique du quotidien", "flash", "Donne-moi des conseils concrets et réalistes pour : [situation]"),
                GuidedFunction("life_ideas", "Idées", "Trouver de l'inspiration", "muse", "Propose 10 idées originales et faisables pour : [occasion ou besoin]"),
                GuidedFunction("life_decision", "Aide à la décision", "Choisir sereinement", "abyss", "Aide-moi à décider entre [option 1] et [option 2] en listant risques, bénéfices et critères clés.")
            )
        )
    )
}
