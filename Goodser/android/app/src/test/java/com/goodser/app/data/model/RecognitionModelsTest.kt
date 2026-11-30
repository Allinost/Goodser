package com.goodser.app.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionModelsTest {
    private val gson = Gson()

    @Test
    fun `parses recognition job from backend response`() {
        val json = """
            {
              "id": "rid-1",
              "inventory_id": "inv-1",
              "image_url": "https://example.com/scan.jpg",
              "mode": "multi",
              "status": "succeeded",
              "items": [
                {
                  "id": 7,
                  "product_id": "p1",
                  "quantity": 2,
                  "confidence": 0.93,
                  "confirmed": true,
                  "alternatives": [
                    {"product_id": "p1", "source_type": "product", "name": "雨夜/收款码", "code": "A-A-0001", "score": 0.93},
                    {"product_id": "p2", "source_type": "product", "name": "雨夜-吴邪", "score": 0.61},
                    {"source_type": "catalog_item", "source_id": "c1", "name": "图鉴候选", "score": 0.4}
                  ]
                }
              ],
              "groups": [
                {"product_id": "p1", "name": "雨夜/收款码", "quantity": 2, "score": 0.93, "item_ids": [7]}
              ]
            }
        """.trimIndent()

        val job = gson.fromJson(json, RecognitionJob::class.java)

        assertEquals("rid-1", job.jobId)
        assertEquals("succeeded", job.status)
        assertTrue(job.isFinished)
        assertFalse(job.isRunning)
        assertEquals(1, job.items?.size)

        val item = job.items!!.first()
        assertEquals(7L, item.id)
        assertEquals("p1", item.productId)
        assertEquals(2, item.quantity)
        assertTrue(item.confirmed)
        assertEquals(3, item.alternatives?.size)
        assertEquals("雨夜/收款码", item.alternatives!!.first().name)
        assertEquals("product", item.alternatives!!.first().sourceType)
        assertNull(item.alternatives!![2].productId)

        val group = job.groups!!.first()
        assertEquals(listOf(7L), group.itemIds)
        assertEquals(2, group.quantity)
    }

    @Test
    fun `jobId falls back to legacy _id`() {
        val job = gson.fromJson("""{"_id":"legacy-1","status":"pending"}""", RecognitionJob::class.java)
        assertEquals("legacy-1", job.jobId)
        assertTrue(job.isRunning)
        assertFalse(job.isFinished)
    }

    @Test
    fun `candidate display name falls back to code then product id`() {
        assertEquals("名称", RecognitionCandidate(productId = "p1", name = "名称", code = "C1").displayName)
        assertEquals("C1", RecognitionCandidate(productId = "p1", code = "C1").displayName)
        assertEquals("p1234567", RecognitionCandidate(productId = "p1234567").displayName)
        assertEquals("未知商品", RecognitionCandidate().displayName)
    }
}
