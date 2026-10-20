package com.audio.nplayer.core.scanner.logic

/**
 * Natural ("human") order: digit runs compare numerically, so "2" < "10" and
 * "Chapter 9" < "Chapter 10". Case-insensitive; ties fall back to fewer leading zeros,
 * then to a case-sensitive comparison so the order is total and stable.
 */
object NaturalOrder : Comparator<String> {

    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                val endA = digitRunEnd(a, i)
                val endB = digitRunEnd(b, j)
                val cmp = compareNumeric(a, i, endA, b, j, endB)
                if (cmp != 0) return cmp
                i = endA
                j = endB
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        val lengthCmp = (a.length - i).compareTo(b.length - j)
        if (lengthCmp != 0) return lengthCmp
        val zeros = leadingZeroCount(a).compareTo(leadingZeroCount(b))
        return if (zeros != 0) zeros else a.compareTo(b)
    }

    /** Compares relative paths segment by segment ("CD1/02.mp3" vs "CD2/01.mp3"). */
    val paths: Comparator<String> = Comparator { a, b ->
        val sa = a.split('/')
        val sb = b.split('/')
        for (k in 0 until minOf(sa.size, sb.size)) {
            val c = compare(sa[k], sb[k])
            if (c != 0) return@Comparator c
        }
        sa.size.compareTo(sb.size)
    }

    private fun digitRunEnd(s: String, start: Int): Int {
        var k = start
        while (k < s.length && s[k].isDigit()) k++
        return k
    }

    private fun compareNumeric(a: String, sa: Int, ea: Int, b: String, sb: Int, eb: Int): Int {
        var ia = sa
        var ib = sb
        while (ia < ea - 1 && a[ia] == '0') ia++
        while (ib < eb - 1 && b[ib] == '0') ib++
        val lenCmp = (ea - ia).compareTo(eb - ib)
        if (lenCmp != 0) return lenCmp
        while (ia < ea) {
            val c = a[ia].compareTo(b[ib])
            if (c != 0) return c
            ia++
            ib++
        }
        return 0
    }

    private fun leadingZeroCount(s: String): Int {
        var count = 0
        var inRun = false
        for (c in s) {
            if (c.isDigit()) {
                if (!inRun && c == '0') count++
                inRun = true
            } else {
                inRun = false
            }
        }
        return count
    }
}
