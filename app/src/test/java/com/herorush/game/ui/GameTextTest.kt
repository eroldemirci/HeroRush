package com.herorush.game.ui

import com.google.common.truth.Truth.assertThat
import com.herorush.game.progression.HeroCatalog
import com.herorush.game.progression.ItemCatalog
import com.herorush.game.progression.MetaUpgrades
import com.herorush.game.render.HeroLooks
import com.herorush.game.ui.i18n.AppLanguage
import com.herorush.game.ui.i18n.GameText
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every game data id has a name, a look, and every English string has a Turkish translation. */
class GameTextTest {
    @Test
    fun `every catalog id has a display name`() {
        assertThat(GameText.itemNames.keys).containsExactlyElementsIn(ItemCatalog.all.map { it.id })
        assertThat(GameText.upgradeNames.keys).containsExactlyElementsIn(MetaUpgrades.all.map { it.id })
        assertThat(GameText.heroNames.keys).containsExactlyElementsIn(HeroCatalog.all.map { it.id })
        assertThat(GameText.heroTaglines.keys).containsExactlyElementsIn(HeroCatalog.all.map { it.id })
    }

    @Test
    fun `every hero has a look`() {
        assertThat(HeroLooks.byId.keys).containsExactlyElementsIn(HeroCatalog.all.map { it.id })
        assertThat(HeroLooks.capes).hasSize(HeroCatalog.CAPE_COLOR_COUNT)
    }

    @Test
    fun `every translatable English string exists in Turkish and vice versa`() {
        val en = translatableNames(File("src/main/res/values/strings.xml"))
        val tr = names(File("src/main/res/values-tr/strings.xml"))
        assertThat(tr).containsExactlyElementsIn(en)
    }

    @Test
    fun `language tags round-trip`() {
        AppLanguage.entries.forEach { assertThat(AppLanguage.fromTag(it.tag)).isEqualTo(it) }
        assertThat(AppLanguage.fromTag("xx")).isEqualTo(AppLanguage.SYSTEM)
    }

    private fun elements(file: File): List<Element> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val root = doc.documentElement
        return (0 until root.childNodes.length).map { root.childNodes.item(it) }.filterIsInstance<Element>()
    }

    private fun translatableNames(file: File) =
        elements(file).filter { it.getAttribute("translatable") != "false" }.map { it.tagName + ":" + it.getAttribute("name") }

    private fun names(file: File) = elements(file).map { it.tagName + ":" + it.getAttribute("name") }
}
