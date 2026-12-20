package com.local.installmentreminder.data

import com.local.installmentreminder.domain.*
import org.json.*
import java.io.InputStream
import java.time.Instant

object BackupCodec {
 const val MAX_BYTES=20*1024*1024
 fun encode(s:Snapshot,now:Instant):String {
  Rules.validate(s,backupLimits=true)
  val data=JSONObject()
  data.put("loans",JSONArray().also { a -> s.loans.forEach { l -> a.put(JSONObject().put("id",l.id).put("title",l.title).put("amountToman",l.amount).put("installmentCount",l.count).put("firstDueEpochDay",l.first).put("originalAnchorDay",l.anchor).put("createdAt",l.createdAt).put("updatedAt",l.updatedAt)) } })
  data.put("installments",JSONArray().also { a -> s.installments.forEach { i -> a.put(JSONObject().put("id",i.id).put("loanId",i.loanId).put("sequenceNo",i.sequence).put("dueEpochDay",i.due).put("anchorDay",i.anchor).put("paid",i.paid).put("paidAt",i.paidAt?:JSONObject.NULL).put("paymentSource",i.source).put("amountOverrideToman",i.amountOverride?:JSONObject.NULL)) } })
  data.put("policies",JSONArray().also { a -> s.policies.forEach { p -> a.put(JSONObject().put("scope",p.scope).put("hour",p.hour).put("minute",p.minute).put("offsetDays",p.offset).put("intervalHours",p.intervalHours)) } })
  data.put("settings",JSONObject().put("lastBackupAt",s.settings.lastBackupAt?:JSONObject.NULL).put("onboarded",s.settings.onboarded).put("themeMode",s.settings.themeMode))
  return JSONObject().put("formatVersion",2).put("appVersion","1.4.0").put("exportedAt",now.toString()).put("referenceZone","Asia/Tehran").put("data",data).toString(2)
 }
 fun read(input:InputStream):Snapshot {
  val out=java.io.ByteArrayOutputStream(); val buf=ByteArray(8192)
  while(true) { val n=input.read(buf); if(n<0)break; require(out.size()+n<=MAX_BYTES) { "فایل بیشتر از ۲۰ مگابایت است" }; out.write(buf,0,n) }
  val decoder=Charsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
  return decode(decoder.decode(java.nio.ByteBuffer.wrap(out.toByteArray())).toString())
 }
 private fun JSONObject.num(k:String):Long { val v=get(k); require(v is Int || v is Long) { "نوع عددی نامعتبر: $k" }; return (v as Number).toLong() }
 private fun JSONObject.int(k:String):Int { val n=num(k); require(n in Int.MIN_VALUE..Int.MAX_VALUE); return n.toInt() }
 private fun JSONObject.str(k:String):String { val v=get(k); require(v is String); return v }
 private fun JSONObject.bool(k:String):Boolean { val v=get(k); require(v is Boolean); return v }
 private fun JSONObject.nullLong(k:String):Long? { require(has(k)); return if(isNull(k))null else num(k) }
 private fun <T> rows(a:JSONArray,parse:(JSONObject)->T):List<T> { require(a.length()<=100000); return (0 until a.length()).map { parse(a.getJSONObject(it)) } }
 fun decode(text:String):Snapshot {
  require(text.toByteArray(Charsets.UTF_8).size<=MAX_BYTES)
  val root=JSONObject(text); val version=root.int("formatVersion"); require(version in 1..2) { "نسخه فایل پشتیبانی نمی‌شود" }; require(root.str("referenceZone")=="Asia/Tehran")
  Instant.parse(root.str("exportedAt")); val d=root.getJSONObject("data"); val settings=d.getJSONObject("settings")
  val s=Snapshot(
   rows(d.getJSONArray("loans")) { Loan(it.str("id"),it.str("title"),it.num("amountToman"),it.int("installmentCount"),it.num("firstDueEpochDay"),it.int("originalAnchorDay"),it.num("createdAt"),it.num("updatedAt")) },
   rows(d.getJSONArray("installments")) { Installment(it.str("id"),it.str("loanId"),it.int("sequenceNo"),it.num("dueEpochDay"),it.int("anchorDay"),it.bool("paid"),it.nullLong("paidAt"),it.str("paymentSource"),if(version==2 || it.has("amountOverrideToman"))it.nullLong("amountOverrideToman") else null) },
   rows(d.getJSONArray("policies")) { Policy(it.str("scope"),it.int("hour"),it.int("minute"),it.int("offsetDays"),if(version==2 || it.has("intervalHours"))it.int("intervalHours") else 24) },
   Settings(settings.nullLong("lastBackupAt"),settings.bool("onboarded"),if(settings.has("themeMode"))settings.str("themeMode") else "SYSTEM"))
  Rules.validate(s,backupLimits=true); return s
 }
}
