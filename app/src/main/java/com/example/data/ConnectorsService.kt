package com.example.data

data class ConnectorDefinition(
    val id: String,
    val name: String,
    val scopeDescription: String,
    val note: String
)

/**
 * Classe UNIQUE dédiée aux connecteurs OAuth en lecture seule.
 * Aucun jeton n'est jamais stocké ni affiché dans l'application.
 */
object ConnectorsService {
    val supportedConnectors: List<ConnectorDefinition> = listOf(
        ConnectorDefinition(
            id = "gmail",
            name = "Gmail",
            scopeDescription = "Lecture seule des e-mails (gmail.readonly)",
            note = "Nécessite l'activation du scope OAuth dans Google Cloud Console."
        ),
        ConnectorDefinition(
            id = "calendar",
            name = "Google Agenda",
            scopeDescription = "Lecture seule des événements (calendar.readonly)",
            note = "Permet de résumer votre planning sur demande explicite."
        ),
        ConnectorDefinition(
            id = "drive",
            name = "Google Drive",
            scopeDescription = "Lecture seule des fichiers (drive.readonly)",
            note = "Aucun fichier n'est lu sans demande explicite."
        )
    )
}
