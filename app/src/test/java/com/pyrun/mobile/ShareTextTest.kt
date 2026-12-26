package com.pyrun.mobile

import com.pyrun.mobile.files.ShareText
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ShareTextTest {
    private val pkg = "com.pyrun.mobile"

    @Test fun `file name and source, with output set apart`() {
        assertEquals("===== a.py =====\nprint(1)\n", ShareText.compose("a.py", "print(1)", null))
        assertEquals(
            "===== a.py =====\nprint(1)\n\n===== Output =====\n1\n",
            ShareText.compose("a.py", "print(1)\n", "1\n")
        )
        assertFalse("Output" in ShareText.compose("a.py", "x", "  \n"))
    }

    @Test fun `private folders are removed from output`() {
        for (root in listOf(
            "/data/user/0/$pkg", "/data/data/$pkg", "/data/user_de/10/$pkg", "/mnt/expand/ab-12/user/0/$pkg"
        )) {
            val scrubbed = ShareText.scrubPaths(
                "File \"$root/files/projects/p/helper.py\", line 2\n$root/files/chaquopy/x.py\ncwd=$root\n", pkg
            )
            assertEquals("File \"p/helper.py\", line 2\n<app>/files/chaquopy/x.py\ncwd=<app>\n", scrubbed)
        }
    }

    @Test fun `other text and other packages are left alone`() {
        val text = "/data/data/com.pyrun.mobileother/x and /sdcard/y"
        assertEquals(text, ShareText.scrubPaths(text, pkg))
    }

    @Test fun `clipping keeps the start and counts what is left out`() {
        assertEquals(ShareText.Clip("a\nb\n", 2), ShareText.clip("a\nb\nc\nd\n", 2, 1000))
        assertEquals(ShareText.Clip("abc", 1), ShareText.clip("abcdef", 10, 3))
        assertEquals(ShareText.Clip("a\nb", 0), ShareText.clip("a\nb", 2, 1000))
    }

    @Test fun `clipping output keeps the end`() {
        assertEquals(ShareText.Clip("c\nd\n", 2), ShareText.clip("a\nb\nc\nd\n", 2, 1000, keepEnd = true))
        assertEquals(ShareText.Clip("def", 1), ShareText.clip("abcdef", 10, 3, keepEnd = true))
        assertEquals(ShareText.Clip("a\nb", 0), ShareText.clip("a\nb", 2, 1000, keepEnd = true))
    }
}
