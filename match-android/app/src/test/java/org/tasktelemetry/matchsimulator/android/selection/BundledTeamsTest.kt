package org.tasktelemetry.matchsimulator.android.selection

import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.InputStream
import java.nio.file.Path
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.tasktelemetry.matchsimulator.android.ExampleTeams
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader

class BundledTeamsTest {

    private val reader = TeamFileReader.italian()

    @Test
    fun theIncludedExampleTeamsAreBothValid() {
        val teams = BundledTeams(ExampleTeams.assets(), reader).list()

        assertThat(teams).hasSize(2).allMatch { it is BundledTeam.Valid }
    }

    @Test
    fun teamsAreListedByFileNameAndAnInvalidFileIsShownByFileNameWithTheMessageNamingTheAssetPath() {
        val validContent = ExampleTeams.assets().open(ExampleTeams.HOME_FILE).use { it.readAllBytes() }
        val assets = InMemoryTeamAssets(
            mapOf(
                "zeta.json" to validContent,
                "beta.json" to "not a team file".toByteArray(),
                "alfa.json" to validContent,
            ),
        )

        val teams = BundledTeams(assets, reader).list()

        assertThat(teams.map { it.fileName }).containsExactly("alfa.json", "beta.json", "zeta.json")
        val invalid = teams[1] as BundledTeam.Invalid
        assertThat(invalid.displayName).isEqualTo("beta.json")
        assertThat(invalid.message).contains(Path.of("teams", "beta.json").toString())
        val valid = teams[0] as BundledTeam.Valid
        assertThat(valid.displayName).isEqualTo(valid.squad.name())
        assertThat(valid.displayName).isNotEqualTo("alfa.json")
    }

    @Test
    fun aFileThatIsNotValidUtf8IsShownAsInvalidWithTheNotReadableMessageInsteadOfBeingAccepted() {
        val brokenContent = byteArrayOf('{'.code.toByte(), 0xC3.toByte(), 0x28)
        val assets = InMemoryTeamAssets(mapOf("rotta.json" to brokenContent))

        val teams = BundledTeams(assets, reader).list()

        val invalid = teams.single() as BundledTeam.Invalid
        assertThat(invalid.message).contains(Path.of("teams", "rotta.json").toString())
        assertThat(invalid.message).contains("non può essere letto")
    }

    @Test
    fun anAssetThatCannotBeOpenedIsShownAsInvalidWithTheNotReadableMessageInsteadOfClosingTheApp() {
        val assets = object : TeamAssets {
            override fun fileNames(): List<String> = listOf("sottocartella")

            override fun open(fileName: String): InputStream = throw FileNotFoundException(fileName)
        }

        val teams = BundledTeams(assets, reader).list()

        val invalid = teams.single() as BundledTeam.Invalid
        assertThat(invalid.message).contains(Path.of("teams", "sottocartella").toString())
        assertThat(invalid.message).contains("non può essere letto")
    }

    private class InMemoryTeamAssets(private val contents: Map<String, ByteArray>) : TeamAssets {

        override fun fileNames(): List<String> = contents.keys.toList()

        override fun open(fileName: String): InputStream = ByteArrayInputStream(contents.getValue(fileName))
    }
}
