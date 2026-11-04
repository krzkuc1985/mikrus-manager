package dev.kkucharski.mikrusmanager.data.parser

import dev.kkucharski.mikrusmanager.data.remote.dto.DbInfoDto
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential

/**
 * Parser `/db`. Odpowiedź zawiera tekstowe bloki (mysql/psql/mongo) z liniami
 * `Server:`, `login:`, `Haslo:`, `Baza:`, a dla mongo także `Host:`/`Port:`.
 */
object DbCredentialsParser {

    fun parse(dto: DbInfoDto): List<DatabaseCredential> = listOfNotNull(
        dto.mysql?.takeIf { it.isNotBlank() }?.let { parseBlob("MySQL", it) },
        dto.psql?.takeIf { it.isNotBlank() }?.let { parseBlob("PostgreSQL", it) },
        dto.mongo?.takeIf { it.isNotBlank() }?.let { parseBlob("MongoDB", it) },
    )

    private fun parseBlob(type: String, blob: String): DatabaseCredential {
        fun field(vararg names: String): String? {
            for (line in blob.lineSequence()) {
                val idx = line.indexOf(':')
                if (idx <= 0) continue
                val key = line.substring(0, idx).trim()
                if (names.any { key.equals(it, ignoreCase = true) }) {
                    return line.substring(idx + 1).trim().ifBlank { null }
                }
            }
            return null
        }

        return DatabaseCredential(
            type = type,
            host = field("server", "host"),
            port = field("port"),
            login = field("login", "user"),
            password = field("haslo", "hasło", "password"),
            database = field("baza", "database"),
        )
    }
}
