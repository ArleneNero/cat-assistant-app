package com.example

import com.example.parser.TransactionParser
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun testNominalParsing() {
    // 30rb -> 30000
    val res1 = TransactionParser.parse("Ayam 30rb")
    assertEquals(30000L, res1[0].amount)

    // 15k -> 15000
    val res2 = TransactionParser.parse("Es teh 15k")
    assertEquals(15000L, res2[0].amount)

    // 1.5 juta -> 1500000
    val res3 = TransactionParser.parse("Gaji 1.5 juta")
    assertEquals(1500000L, res3[0].amount)

    // 1,5jt -> 1500000
    val res4 = TransactionParser.parse("Sewa 1,5jt")
    assertEquals(1500000L, res4[0].amount)

    // Raw dots 20.000 -> 20000
    val res5 = TransactionParser.parse("Ayam bakar 20.000")
    assertEquals(20000L, res5[0].amount)
  }

  @Test
  fun testQtyAndUnitParsing() {
    // Unit word: ayam goreng 2 pcs 15rb -> qty = 2, amount = 15000, description = "Ayam goreng"
    val res1 = TransactionParser.parse("ayam goreng 2 pcs 15rb")
    assertEquals(1, res1.size)
    assertEquals(2, res1[0].qty)
    assertEquals("pcs", res1[0].unitWord)
    assertEquals(15000L, res1[0].amount)
    assertEquals("Ayam goreng", res1[0].description)

    // Space style qty: 2 15 ribu -> qty = 2, amount = 15000
    val res2 = TransactionParser.parse("Ayam Bakar 2 15 ribu")
    assertEquals(2, res2[0].qty)
    assertEquals(15000L, res2[0].amount)
  }

  @Test
  fun testMultiTransactionParsing() {
    // ayam 2 pcs 15rb dan bebek 1 pcs 10rb -> 2 transactions
    val results = TransactionParser.parse("ayam 2 pcs 15rb dan bebek 1 pcs 10rb")
    assertEquals(2, results.size)
    assertTrue(results[0].isMultiTransaction)

    assertEquals("Ayam", results[0].description)
    assertEquals(2, results[0].qty)
    assertEquals(15000L, results[0].amount)

    assertEquals("Bebek", results[1].description)
    assertEquals(1, results[1].qty)
    assertEquals(10000L, results[1].amount)
  }

  @Test
  fun testParseFinanceSpecificInput() {
    val categories = listOf(
      com.example.data.local.Category(id = 1, name = "Makanan", color = "red", icon = "food", isQtyOn = true),
      com.example.data.local.Category(id = 2, name = "Transport", color = "blue", icon = "car", isQtyOn = false)
    )
    val result = com.example.parser.parseFinance("Makanan siomay 2 10rb", categories)
    println("DEBUG PARSER: desc=${result.financeDescription}, category=${result.financeCategory}, qty=${result.financeQty}, price=${result.financeUnitPrice}")
    assertEquals("Makanan", result.financeCategory)
    assertEquals(2, result.financeQty)
    assertEquals(5000L, result.financeUnitPrice)
    assertEquals("Siomay", result.financeDescription)
  }

  @Test
  fun testMoshiSerialization() {
    val moshi = com.squareup.moshi.Moshi.Builder()
      .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
      .build()
    val type = com.squareup.moshi.Types.newParameterizedType(
      Map::class.java,
      String::class.java,
      com.squareup.moshi.Types.newParameterizedType(List::class.java, com.example.ui.chat.ChatMessage::class.java)
    )
    val adapter = moshi.adapter<Map<String, List<com.example.ui.chat.ChatMessage>>>(type)

    val msg1 = com.example.ui.chat.ChatMessage(
      id = "1",
      type = com.example.ui.chat.MessageType.USER_TEXT,
      text = "Hello world",
      timestamp = "12:00",
      timestampMs = 123456789L
    )
    val msg2 = com.example.ui.chat.ChatMessage(
      id = "2",
      type = com.example.ui.chat.MessageType.CAT_BUBBLE,
      text = "Hi meow!",
      timestamp = "12:01",
      timestampMs = 123456790L,
      slot = com.example.ui.chat.Slot.CATEGORY,
      options = listOf(com.example.ui.chat.Option("Food", "food")),
      mode = com.example.ui.chat.InputMode.QUIZ
    )

    val map = mapOf("1-Keuangan" to listOf(msg1, msg2))
    
    try {
      val json = adapter.toJson(map)
      println("DEBUG MOSHI: JSON = $json")
      assertNotNull(json)
      
      val deserialized = adapter.fromJson(json)
      assertNotNull(deserialized)
      assertEquals(1, deserialized!!.size)
      assertEquals(2, deserialized["1-Keuangan"]!!.size)
      assertEquals("Hello world", deserialized["1-Keuangan"]!![0].text)
      assertEquals(com.example.ui.chat.Slot.CATEGORY, deserialized["1-Keuangan"]!![1].slot)
      println("DEBUG MOSHI: Serialization and Deserialization successful!")
    } catch (e: Exception) {
      fail("Moshi serialization failed: ${e.message}")
    }
  }
}
