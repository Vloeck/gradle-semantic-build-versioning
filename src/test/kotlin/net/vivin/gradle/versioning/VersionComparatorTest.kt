package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.*
import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class VersionComparatorTest {
    @TestFactory
    fun comparisons() = listOf(
        Triple("0.0.1", 0, "0.0.1"),
        Triple("0.0.1", -1, "0.0.2"),
        Triple("0.0.10", 1, "0.0.2"),
        Triple("0.0.1", 1, "0.0.1-alpha"),
        Triple("0.0.1-2", -1, "0.0.1-3"),
        Triple("0.0.1-alpha.2", -1, "0.0.1-alpha.3"),
        Triple("0.0.1-x", -1, "0.0.1-y"),
        Triple("0.0.1-alpha.x", -1, "0.0.1-alpha.y"),
        Triple("0.0.1-999", -1, "0.0.1-alpha"),
        Triple("0.0.1-alpha.999", -1, "0.0.1-alpha.beta"),
        Triple("0.0.1-alpha.999.0", -1, "0.0.1-alpha.beta.1"),
        Triple("3.0.1-alpha.beta.gamma", -1, "3.0.1-alpha.beta.gamma.delta"),
        Triple("3.0.1-alpha.beta.gamma.delta", -1, "3.0.1-beta"),
        Triple("3.0.1-alpha.beta.gamma.delta", -1, "4.0.1"),
        Triple("3.0.1-alpha.beta.gamma.delta", -1, "3.1.1"),
    ).map { (a, sign, b) -> dynamicTest("$a compares $sign to $b") {
        val comparator = VersionComparator()
        assertEquals(sign, comparator.compare(a, b).compareTo(0))
        assertEquals(-sign, comparator.compare(b, a).compareTo(0))
    } }
}
