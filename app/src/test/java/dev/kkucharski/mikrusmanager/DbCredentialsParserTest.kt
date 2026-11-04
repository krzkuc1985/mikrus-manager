package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.parser.DbCredentialsParser
import dev.kkucharski.mikrusmanager.data.remote.dto.DbInfoDto

class DbCredentialsParserTest {

    private val dto = DbInfoDto(
        mysql = "Server: mysql.mikr.us\nlogin: xavier657\nHaslo: AAA_111\nBaza: db_xavier657",
        psql = "Server: psql01.mikr.us\nlogin: xavier657\nHaslo: BBB_222\nBaza: db_xavier657",
        mongo = "Baza zalozona\nLogin: xavier657\nBaza: db_xavier657\nHaslo: secretMongo\nHost: mongodb.mikr.dev\nPort: 27017\n",
    )

    @Test
    fun `parses all three databases`() {
        val creds = DbCredentialsParser.parse(dto)
        assertEquals(3, creds.size)
        assertEquals(listOf("MySQL", "PostgreSQL", "MongoDB"), creds.map { it.type })
    }

    @Test
    fun `parses mysql fields`() {
        val mysql = DbCredentialsParser.parse(dto).first()
        assertEquals("mysql.mikr.us", mysql.host)
        assertEquals("xavier657", mysql.login)
        assertEquals("AAA_111", mysql.password)
        assertEquals("db_xavier657", mysql.database)
    }

    @Test
    fun `parses mongo host and port`() {
        val mongo = DbCredentialsParser.parse(dto).last()
        assertEquals("mongodb.mikr.dev", mongo.host)
        assertEquals("27017", mongo.port)
        assertEquals("secretMongo", mongo.password)
    }

    @Test
    fun `ignores blank blobs`() {
        val empty = DbCredentialsParser.parse(DbInfoDto(mysql = null, psql = "", mongo = null))
        assertEquals(0, empty.size)
    }
}
