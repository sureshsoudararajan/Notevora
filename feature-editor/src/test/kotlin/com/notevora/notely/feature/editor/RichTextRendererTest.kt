package com.notevora.notely.feature.editor

import com.notevora.notely.domain.model.RichSpanType
import com.notevora.notely.domain.model.RichTextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextRendererTest {

    @Test
    fun viewerBlocksStripDelimitersAndKeepStyles() {
        val md = """
            # Main Title
            ## Sub Heading
            ### H3 Section
            __underlined__ and **bold** and ==marked== and ~~old~~
            > quoted line
            ---
            - [ ] buy milk
            - bullet item
            1. numbered item
            [Google](https://www.google.com)
        """.trimIndent()

        val blocks = RichTextRenderer.parseViewerBlocks(md, emptyList())
        assertTrue(blocks[0] is ViewerBlock.Heading)
        assertEquals("Main Title", (blocks[0] as ViewerBlock.Heading).text.text)
        assertEquals(1, (blocks[0] as ViewerBlock.Heading).level)
        assertEquals("Sub Heading", (blocks[1] as ViewerBlock.Heading).text.text)
        assertEquals("H3 Section", (blocks[2] as ViewerBlock.Heading).text.text)

        val inlinePara = (blocks[3] as ViewerBlock.Paragraph).text
        assertEquals("underlined and bold and marked and old", inlinePara.text)
        assertTrue(inlinePara.spanStyles.size >= 4)

        assertTrue(blocks[4] is ViewerBlock.Blockquote)
        assertEquals("quoted line", (blocks[4] as ViewerBlock.Blockquote).text.text)
        assertTrue(blocks[5] is ViewerBlock.Divider)
        assertTrue(blocks[6] is ViewerBlock.ChecklistItemBlock)
        assertEquals("buy milk", (blocks[6] as ViewerBlock.ChecklistItemBlock).text.text)
        assertTrue(blocks[7] is ViewerBlock.BulletItem)
        assertTrue(blocks[8] is ViewerBlock.NumberedItem)

        val linkPara = (blocks[9] as ViewerBlock.Paragraph).text
        assertEquals("Google", linkPara.text)
        assertEquals(1, linkPara.getLinkAnnotations(0, linkPara.length).size)
    }

    @Test
    fun richTextSpansMapAccuratelyAfterStrippingMarkdownPrefix() {
        val text = "## Hello world"
        val span = RichTextSpan(start = 3, end = 8, type = RichSpanType.HIGHLIGHT, value = "66FFEE58")
        val blocks = RichTextRenderer.parseViewerBlocks(text, listOf(span))
        val heading = blocks.single() as ViewerBlock.Heading
        assertEquals("Hello world", heading.text.text)
        val applied = heading.text.spanStyles.first()
        assertEquals(0, applied.start)
        assertEquals(5, applied.end)
    }

    @Test
    fun trailingTripleBackticksDoNotPoisonFollowingLines() {
        val text = "Hello```inline```\n> quote after\n---"
        val preview = RichTextRenderer.buildAnnotatedPreview(text, emptyList())
        assertEquals(text.length, preview.length)
        val blocks = RichTextRenderer.parseViewerBlocks(text, emptyList())
        assertEquals(3, blocks.size)
        assertTrue(blocks[1] is ViewerBlock.Blockquote)
        assertTrue(blocks[2] is ViewerBlock.Divider)
    }
}
