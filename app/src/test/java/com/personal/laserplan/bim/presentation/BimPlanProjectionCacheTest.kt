package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica que la caché nunca confunda revisiones del documento. */
class BimPlanProjectionCacheTest {
    @Test
    fun cacheReusesOnlyTheExactDocumentRevisionAndLevel() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val cache = BimPlanProjectionCache(2)
        val first = cache.project(document, level.id)
        val repeated = cache.project(document, level.id)
        assertSame(first, repeated)

        val node = BimNode(BimNodeId.generate(), level.id, BimPoint2(0.0, 0.0))
        val next = BimCommandProcessor.execute(document, BimCommand.PutNode(node)).document
        val second = cache.project(next, level.id)
        assertNotSame(first, second)
        assertTrue(second is BimProjectionOutcome.Success)
        assertEquals(2, cache.size())
    }

    @Test
    fun cacheEvictsLeastRecentlyUsedEntries() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val cache = BimPlanProjectionCache(1)
        cache.project(document, level.id)
        val node = BimNode(BimNodeId.generate(), level.id, BimPoint2(100.0, 100.0))
        val next = BimCommandProcessor.execute(document, BimCommand.PutNode(node)).document
        cache.project(next, level.id)
        assertEquals(1, cache.size())
    }
}
