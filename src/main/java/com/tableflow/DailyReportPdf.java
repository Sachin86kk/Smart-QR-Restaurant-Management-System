package com.tableflow;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
/** Server-generated, searchable paginated report; no browser print dependency. */
final class DailyReportPdf {
 private static final PDFont REG=new PDType1Font(Standard14Fonts.FontName.HELVETICA),BOLD=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
 private static final float LEFT=42,RIGHT=553,TOP=790,BOTTOM=48;
 private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("dd MMM HH:mm").withLocale(Locale.ENGLISH).withZone(ZoneId.of("Asia/Kolkata"));
 static String time(Object value){return value instanceof Number n?TIME.format(Instant.ofEpochSecond(n.longValue())):"-";}
 static String money(Object value){return String.format(Locale.US,"INR %,.2f",value instanceof Number n?n.longValue()/100.0:0);}
 static String val(Map<String,Object> r,String key){return Objects.toString(r.get(key),"");}
 @SuppressWarnings("unchecked") static List<Map<String,Object>> rows(Map<String,Object> r,String key){return (List<Map<String,Object>>)r.get(key);}
 @SuppressWarnings("unchecked") static Map<String,Object> map(Map<String,Object> r,String key){return (Map<String,Object>)r.get(key);}
 static String printable(String s){StringBuilder b=new StringBuilder();for(int i=0;i<s.length();){int cp=s.codePointAt(i);i+=Character.charCount(cp);String ch=new String(Character.toChars(cp));if(Character.isWhitespace(cp)){b.append(' ');continue;}try{REG.encode(ch);b.append(ch);}catch(Exception e){b.append('?');}}return b.toString();}
 static byte[] render(Map<String,Object> r)throws IOException{try(PDDocument doc=new PDDocument();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
  doc.getDocumentInformation().setTitle("TableFlow Daily Report "+r.get("date"));var s=map(r,"summary");var restaurant=map(r,"restaurant");
  try(Writer w=new Writer(doc,val(r,"date"))){
   w.heading("Daily operations & payment report");w.line(val(restaurant,"seller_name")+" | "+val(r,"date")+" (IST)",12,true);if(!val(restaurant,"gstin").isBlank())w.line("GSTIN: "+val(restaurant,"gstin"),10,false);w.line("Generated: "+time(r.get("generated_at"))+" IST",10,false);
   w.section("Daily summary");w.line("Payments collected: "+money(s.get("collected"))+" | "+s.get("payment_count")+" transactions",15,true);w.line("Cash "+money(s.get("cash"))+"   UPI "+money(s.get("upi"))+"   Card "+money(s.get("card")),10,false);
   w.line("Tickets "+s.get("orders")+" | Main "+s.get("main_orders")+" | Sub-orders "+s.get("suborders")+" | Cancelled "+s.get("cancelled"),10,false);
   w.line("Order value (excluding cancelled): "+money(s.get("order_value"))+" | Cancelled value: "+money(s.get("cancelled_value")),10,false);
   w.line("Invoices generated: "+s.get("invoice_count")+" | Billed "+money(s.get("billed"))+" | Tax "+money(s.get("tax")),10,false);
   w.line("Outstanding invoices at day-end: "+money(s.get("outstanding"))+" | Currently unbilled order value: "+money(s.get("unbilled_value")),10,false);
   w.line("Orders are selected by ticket creation date. Status and cancellation details are current, not a reconstructed historical snapshot. Receipts are selected by payment time, including older bills. Invoice balances use payments up to the selected day-end.",9,false);
   w.section("Order history");if(rows(r,"orders").isEmpty())w.line("No orders on this date.",10,false);
   for(var o:rows(r,"orders")){w.block(48);w.line("#"+o.get("id")+(o.get("parent_order_id")!=null?" (sub-order of #"+o.get("parent_order_id")+")":"")+" | "+o.get("table_label")+" | "+o.get("branch")+" | "+time(o.get("created")),11,true);w.line(o.get("status")+" | "+o.get("source")+" | "+money(o.get("total"))+" | Invoice "+(o.get("invoice_id")==null?"not generated":"#"+o.get("invoice_id")),10,false);for(var i:rows(o,"items")){w.line("  "+i.get("qty")+" x "+i.get("name")+" @ "+money(i.get("price"))+(val(i,"note").isBlank()?"":" | "+val(i,"note")),9,false);}if(!val(o,"cancelled_by").isBlank())w.line("Cancelled by "+val(o,"cancelled_by")+" | "+val(o,"cancel_reason"),9,false);if(o.get("detached_at")!=null)w.line("Released table / pickup | "+val(o,"release_reason"),9,false);w.space(7);}
   w.section("Invoice and outstanding ledger");w.line("Invoices generated or paid on this date, plus all invoices outstanding at day-end.",9,false);if(rows(r,"invoices").isEmpty())w.line("No matching invoices.",10,false);for(var i:rows(r,"invoices")){w.block(40);w.line("Invoice #"+i.get("id")+" | "+i.get("table_label")+" | "+i.get("branch")+" | "+time(i.get("created")),11,true);w.line("Subtotal "+money(i.get("subtotal"))+" | Tax "+money(i.get("tax"))+" | Total "+money(i.get("total")),10,false);w.line("Paid by day-end "+money(i.get("paid"))+" | Received on date "+money(i.get("received_today"))+" | Due "+money(i.get("balance")),10,false);w.space(6);}
   w.section("Payment transaction history");if(rows(r,"payments").isEmpty())w.line("No payments recorded on this date.",10,false);for(var p:rows(r,"payments")){w.block(31);w.line("Payment #"+p.get("id")+" | Invoice #"+p.get("invoice_id")+" | "+p.get("table_label")+" | "+time(p.get("created")),10,true);w.line(p.get("method")+" | "+money(p.get("amount"))+(val(p,"reference").isBlank()?"":" | Ref: "+val(p,"reference")),10,false);w.space(5);}
   w.space(8);w.line("Internal operations report. Amounts reflect recorded receipts, not bank settlement verification.",9,false);
  }doc.save(bytes);return bytes.toByteArray();}
 }
 private static final class Writer implements AutoCloseable{
  private final PDDocument doc;private final String date;private PDPageContentStream out;private float y;private int page;
  Writer(PDDocument doc,String date)throws IOException{this.doc=doc;this.date=date;newPage();}
  void text(String s,float x,float y,float size,PDFont font)throws IOException{out.beginText();out.setFont(font,size);out.newLineAtOffset(x,y);out.showText(printable(s));out.endText();}
  void newPage()throws IOException{if(out!=null)out.close();PDPage p=new PDPage(PDRectangle.A4);doc.addPage(p);out=new PDPageContentStream(doc,p);page++;out.setNonStrokingColor(0.15f,0.12f,0.11f);text("TABLEFLOW  /  DAILY REPORT",LEFT,TOP+15,10,BOLD);text(date+"  |  Page "+page,LEFT,25,9,REG);out.setStrokingColor(0.78f,0.72f,0.67f);out.moveTo(LEFT,TOP+5);out.lineTo(RIGHT,TOP+5);out.stroke();y=TOP-16;}
  void block(float h)throws IOException{if(y-h<BOTTOM)newPage();}
  void space(float h){y-=h;}
  void heading(String s)throws IOException{line(s,19,true);space(5);}
  void section(String s)throws IOException{block(52);space(10);out.setNonStrokingColor(0.62f,0.26f,0.11f);line(s,14,true);out.setNonStrokingColor(0.15f,0.12f,0.11f);space(4);}
  void line(String raw,float size,boolean bold)throws IOException{PDFont font=bold?BOLD:REG;String s=printable(raw);StringBuilder row=new StringBuilder();float width=0;for(int i=0;i<s.length();i++){String ch=s.substring(i,i+1);float cw=font.getStringWidth(ch)*size/1000f;if(width+cw>RIGHT-LEFT&&row.length()>0){emit(row.toString(),size,font);row.setLength(0);width=0;}row.append(ch);width+=cw;}emit(row.toString(),size,font);}
  void emit(String s,float size,PDFont font)throws IOException{block(size+5);text(s,LEFT,y,size,font);y-=size+5;}
  public void close()throws IOException{if(out!=null)out.close();}
 }
}
