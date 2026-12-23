package com.tableflow;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
/** Landscape A4, searchable, paginated financial and operational tables. */
final class DailyReportPdf {
 private static final PDFont REG=new PDType1Font(Standard14Fonts.FontName.HELVETICA),BOLD=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
 private static final PDRectangle PAGE=new PDRectangle(PDRectangle.A4.getHeight(),PDRectangle.A4.getWidth());
 private static final float LEFT=32,RIGHT=PAGE.getWidth()-32,TOP=PAGE.getHeight()-68,BOTTOM=42,W=RIGHT-LEFT;
 private static final int INK=0x263342,MUTED=0x607182,NAVY=0x23394E,TEAL=0x167565,ORANGE=0xB5572B,LINE=0xDCE3E9,PALE=0xF3F6F8,WHITE=0xFFFFFF;
 private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("dd MMM HH:mm").withLocale(Locale.ENGLISH).withZone(ZoneId.of("Asia/Kolkata"));
 static String time(Object value){return value instanceof Number n?TIME.format(Instant.ofEpochSecond(n.longValue())):"-";}
 static String money(Object value){double amount=value instanceof Number n?n.longValue()/100.0:0.0;return String.format(Locale.US,"%,.2f",amount);}
 static String val(Map<String,Object> r,String key){return Objects.toString(r.get(key),"");}
 static String id(Object v){return v==null?"-":"#"+v;}
 static String str(Object v){return Objects.toString(v,"-");}
 static long n(Object v){return v instanceof Number x?x.longValue():0;}
 @SuppressWarnings("unchecked") static List<Map<String,Object>> rows(Map<String,Object> r,String key){return (List<Map<String,Object>>)r.getOrDefault(key,List.of());}
 @SuppressWarnings("unchecked") static Map<String,Object> map(Map<String,Object> r,String key){return (Map<String,Object>)r.getOrDefault(key,Map.of());}
 static String printable(String s){StringBuilder b=new StringBuilder();for(int i=0;i<s.length();){int cp=s.codePointAt(i);i+=Character.charCount(cp);String ch=new String(Character.toChars(cp));if(cp==10){b.append('\n');continue;}if(Character.isWhitespace(cp)){b.append(' ');continue;}try{REG.encode(ch);b.append(ch);}catch(Exception e){b.append('?');}}return b.toString();}
 static float width(String s,float size,PDFont font)throws IOException{return font.getStringWidth(s)*size/1000f;}
 static List<String> wrap(String raw,float max,float size,PDFont font)throws IOException{
  List<String> lines=new ArrayList<>();for(String paragraph:printable(raw).split("\\n",-1)){String line="";for(String word:paragraph.split(" +")){if(word.isEmpty())continue;String candidate=line.isEmpty()?word:line+" "+word;if(width(candidate,size,font)<=max){line=candidate;continue;}if(!line.isEmpty()){lines.add(line);line="";}String piece="";for(int i=0;i<word.length();i++){String next=piece+word.charAt(i);if(!piece.isEmpty()&&width(next,size,font)>max){lines.add(piece);piece="";}piece+=word.charAt(i);}line=piece;}lines.add(line);}return lines;
 }
 record Col(String label,float fraction,boolean numeric){}
 static Col c(String name,float fraction){return new Col(name,fraction,false);}
 static Col num(String name,float fraction){return new Col(name,fraction,true);}
 static byte[] render(Map<String,Object> r)throws IOException{try(PDDocument doc=new PDDocument();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
  doc.getDocumentInformation().setTitle("TableFlow Daily Report "+r.get("date"));var s=map(r,"summary");var restaurant=map(r,"restaurant");
  try(Writer w=new Writer(doc,val(r,"date"),val(restaurant,"seller_name"))){
   w.line("Daily operations & payment report",24,true,NAVY);w.line(val(restaurant,"seller_name")+(val(restaurant,"gstin").isBlank()?"":"   |   GSTIN: "+val(restaurant,"gstin")),12,true,INK);w.line("Report date: "+r.get("date")+" (IST)    |    Generated: "+time(r.get("generated_at"))+" IST    |    All amounts in INR",10,false,MUTED);w.space(12);
   w.kpis(new String[]{"PAYMENTS COLLECTED","TOTAL ORDER VALUE","INVOICED TODAY","OUTSTANDING AT DAY-END"},new String[]{money(s.get("collected")),money(s.get("order_value")),money(s.get("billed")),money(s.get("outstanding"))},new String[]{str(s.get("payment_count"))+" receipts","Excluding cancelled",str(s.get("invoice_count"))+" invoices","Across all invoices"});
   w.section("01   Daily summary");
   w.table("Daily summary",List.of(c("Metric",.30f),num("Count / INR",.20f),c("Metric",.30f),num("Count / INR",.20f)),List.of(
    List.of("Main orders",str(s.get("main_orders")),"Sub-orders",str(s.get("suborders"))),
    List.of("Total tickets",str(s.get("orders")),"Cancelled tickets",str(s.get("cancelled"))),
    List.of("Cancelled order value",money(s.get("cancelled_value")),"Currently unbilled value",money(s.get("unbilled_value"))),
    List.of("Tax on new invoices",money(s.get("tax")),"Payment transactions",str(s.get("payment_count"))),List.of("Discounts on new invoices",money(s.get("discounts")),"","")),null);
   w.section("02   Payment breakdown");
   w.table("Payment breakdown",List.of(c("Cash",.25f),c("UPI",.25f),c("Card",.25f),num("Total received",.25f)),List.of(List.of(money(s.get("cash")),money(s.get("upi")),money(s.get("card")),money(s.get("collected")))),null);
   w.space(6);w.line("Basis: ticket creation date; order states reflect current records. Payments are selected by receipt date, including older invoices. Outstanding uses balances at the selected day-end.",9,false,MUTED);
   w.newPage();
   var statuses=map(s,"statuses");
   if(!statuses.isEmpty()){w.section("03   Order status counts");w.table("Order status counts",List.of(c("Received",.2f),c("Preparing",.2f),c("Ready",.2f),c("Served",.2f),c("Cancelled",.2f)),List.of(List.of(str(statuses.get("Received")),str(statuses.get("Preparing")),str(statuses.get("Ready")),str(statuses.get("Served")),str(statuses.get("Cancelled")))),null);}
   w.section("04   Order history");
   w.line("Every ticket placed on the selected date, including cancelled orders and sub-orders. Order values exclude tax.",9,false,MUTED);
   var orderRows=new ArrayList<List<String>>();var itemRows=new ArrayList<List<String>>();
   for(var o:rows(r,"orders")){
    String info=val(o,"status");if(!val(o,"cancelled_by").isBlank())info+="\nBy "+val(o,"cancelled_by")+(val(o,"cancel_reason").isBlank()?"":" - "+val(o,"cancel_reason"));if(o.get("detached_at")!=null)info+="\nPickup - "+val(o,"release_reason");
    String oid=id(o.get("id"));String parent=o.get("parent_order_id")==null?"Main":id(o.get("parent_order_id"));
    String dishes=rows(o,"items").stream().map(i->str(i.get("qty"))+" x "+val(i,"name")).reduce((a,b)->a+"\n"+b).orElse("-");
    orderRows.add(List.of(oid,parent,val(o,"table_label")+"\n"+val(o,"branch"),time(o.get("created")),val(o,"source"),dishes,info,money(o.get("total")),id(o.get("invoice_id"))));
    for(var i:rows(o,"items"))itemRows.add(List.of(oid,parent,val(o,"table_label"),val(i,"name"),str(i.get("qty")),money(i.get("price")),money(n(i.get("qty"))*n(i.get("price"))),val(i,"note")));
   }
   w.table("Order history",List.of(c("Order ID",.075f),c("Parent ID",.075f),c("Table / branch",.12f),c("Time (IST)",.105f),c("Source",.085f),c("Items",.23f),c("Status / notes",.145f),num("Value (INR)",.10f),c("Invoice",.065f)),orderRows,List.of("Total","","","","","Non-cancelled value","",money(s.get("order_value")),""));
   w.section("05   Item-level details");
   w.line("Item prices and quantities from the original ticket, including cancelled tickets. Refer to the order history for charge status.",9,false,MUTED);
   w.table("Item-level details",List.of(c("Order ID",.085f),c("Parent ID",.085f),c("Table",.10f),c("Item name",.285f),num("Qty",.065f),num("Unit price",.11f),num("Line total",.12f),c("Instructions",.15f)),itemRows,null);
   w.section("06   Invoice and outstanding ledger");
   w.line("New invoices, invoices paid on the date, and all invoices with unpaid balance at the selected day-end. Amounts in INR.",9,false,MUTED);
   var invoiceRows=new ArrayList<List<String>>();
   for(var i:rows(r,"invoices"))invoiceRows.add(List.of(id(i.get("id")),val(i,"table_label")+"\n"+val(i,"branch"),time(i.get("created")),money(i.get("subtotal")),money(i.get("discount_amount"))+(val(i,"discount_name").isBlank()?"":"\n"+val(i,"discount_name")+" "+money(n(i.get("discount_amount"))-n(i.get("extra_discount_amount"))))+(n(i.get("extra_discount_bps"))>0?"\nExtra "+(n(i.get("extra_discount_bps"))/100.0)+"%: "+money(i.get("extra_discount_amount")):""),money(i.get("tax")),money(i.get("total")),money(i.get("paid")),money(i.get("received_today")),money(i.get("balance"))));
   w.table("Invoice and outstanding ledger",List.of(c("Invoice",.07f),c("Table / branch",.12f),c("Generated (IST)",.11f),num("Subtotal",.10f),num("Discount",.12f),num("Tax",.07f),num("Total",.10f),num("Paid by day-end",.10f),num("Received on date",.11f),num("Due",.10f)),invoiceRows,List.of("","","","","","","","","Outstanding",money(s.get("outstanding"))));
   w.section("07   Payment transaction history");
   var paymentRows=new ArrayList<List<String>>();for(var p:rows(r,"payments"))paymentRows.add(List.of(id(p.get("id")),id(p.get("invoice_id")),val(p,"table_label")+"\n"+val(p,"branch"),time(p.get("created")),val(p,"method"),val(p,"reference").isBlank()?"-":val(p,"reference"),money(p.get("amount"))));
   w.table("Payment transaction history",List.of(c("Payment ID",.105f),c("Invoice ID",.105f),c("Table / branch",.17f),c("Time (IST)",.14f),c("Method",.10f),c("Reference",.25f),num("Amount (INR)",.13f)),paymentRows,List.of("Total","","","","","Actual receipts",money(s.get("collected"))));
   w.space(8);w.line("Internal operations report. Receipts are recorded by staff, not bank settlement verification. All amounts in INR.",9,false,MUTED);
  }doc.save(bytes);return bytes.toByteArray();}
 }
 private static final class Writer implements AutoCloseable{
  private final PDDocument doc;private final String date,restaurant;private PDPageContentStream out;private float y;private int page;
  Writer(PDDocument doc,String date,String restaurant)throws IOException{this.doc=doc;this.date=date;this.restaurant=restaurant;newPage();}
  void color(int rgb)throws IOException{out.setNonStrokingColor(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f);}
  void rect(float x,float bottom,float w,float h,int rgb)throws IOException{color(rgb);out.addRect(x,bottom,w,h);out.fill();}
  void rule(float x,float y,float x2,float y2)throws IOException{out.setStrokingColor(.86f,.89f,.91f);out.setLineWidth(.45f);out.moveTo(x,y);out.lineTo(x2,y2);out.stroke();}
  void text(String s,float x,float y,float size,PDFont font,int rgb)throws IOException{color(rgb);out.beginText();out.setFont(font,size);out.newLineAtOffset(x,y);out.showText(printable(s).replace('\n',' '));out.endText();}
  void newPage()throws IOException{if(out!=null)out.close();PDPage p=new PDPage(PAGE);doc.addPage(p);out=new PDPageContentStream(doc,p);page++;rect(0,PAGE.getHeight()-40,PAGE.getWidth(),40,NAVY);text("TABLEFLOW  /  DAILY REPORT",LEFT,PAGE.getHeight()-25,12,BOLD,WHITE);text(date+"  |  IST",RIGHT-108,PAGE.getHeight()-25,10,REG,WHITE);rule(LEFT,32,RIGHT,32);text("TableFlow  |  Confidential - Internal use",LEFT,19,8,REG,MUTED);text("Page "+page,RIGHT-45,19,8,REG,MUTED);y=TOP;}
  void block(float h)throws IOException{if(y-h<BOTTOM)newPage();}
  void space(float h){y-=h;}
  void line(String s,float size,boolean bold,int rgb)throws IOException{PDFont f=bold?BOLD:REG;for(String l:wrap(s,W,size,f)){block(size+5);text(l,LEFT,y-size,size,f,rgb);y-=size+5;}}
  void section(String s)throws IOException{block(85);space(10);line(s,14,true,NAVY);space(4);}
  void kpis(String[] labels,String[] values,String[] hints)throws IOException{block(80);float gap=10,cw=(W-3*gap)/4;for(int i=0;i<4;i++){float x=LEFT+i*(cw+gap);rect(x,y-70,cw,70,PALE);rect(x,y-70,3,70,i==0?TEAL:ORANGE);text(labels[i],x+10,y-16,8,BOLD,MUTED);float size=17;while(size>9&&width(values[i],size,BOLD)>cw-20)size--;text(values[i],x+10,y-39,size,BOLD,i==0?TEAL:NAVY);text(hints[i],x+10,y-57,8,REG,MUTED);}y-=82;}
  List<List<String>> cellLines(List<Col> cols,List<String> row,float size,PDFont f)throws IOException{var lines=new ArrayList<List<String>>();for(int i=0;i<cols.size();i++)lines.add(wrap(i<row.size()?row.get(i):"",W*cols.get(i).fraction()-12,size,f));return lines;}
  int count(List<List<String>> lines){return lines.stream().mapToInt(List::size).max().orElse(1);}
  void header(List<Col> cols)throws IOException{var lines=cellLines(cols,cols.stream().map(Col::label).toList(),9,BOLD);float h=count(lines)*11+12;draw(cols,lines,0,count(lines),h,9,11,BOLD,NAVY,WHITE);}
  void continued(String title,List<Col> cols)throws IOException{newPage();line(title+" (continued)",13,true,NAVY);space(5);header(cols);}
  void draw(List<Col> cols,List<List<String>> lines,int from,int count,float h,float size,float leading,PDFont font,int bg,int fg)throws IOException{
   rect(LEFT,y-h,W,h,bg);float x=LEFT;for(int i=0;i<cols.size();i++){float cw=W*cols.get(i).fraction();var ls=lines.get(i);for(int j=0;j<count&&from+j<ls.size();j++){String s=ls.get(from+j);float tx=cols.get(i).numeric()?x+cw-6-width(s,size,font):x+6;text(s,tx,y-6-size-j*leading,size,font,fg);}if(i>0)rule(x,y,x,y-h);x+=cw;}rule(LEFT,y-h,RIGHT,y-h);y-=h;
  }
  void table(String title,List<Col> cols,List<List<String>> rows,List<String> total)throws IOException{
   block(65);header(cols);if(rows.isEmpty()){var blank=new ArrayList<String>(Collections.nCopies(cols.size(),""));blank.set(0,"No records");draw(cols,cellLines(cols,blank,9,REG),0,2,33,9,11,REG,WHITE,MUTED);}
   int i=0;for(var row:rows){var lines=cellLines(cols,row,9,REG);int length=count(lines),offset=0;float full=length*11+12;if(full<=PAGE.getHeight()-160&&y-full<BOTTOM)continued(title,cols);while(offset<length){int available=(int)((y-BOTTOM-12)/11);if(available<1){continued(title,cols);available=(int)((y-BOTTOM-12)/11);}int take=Math.min(available,length-offset);draw(cols,lines,offset,take,take*11+12,9,11,REG,i%2==0?WHITE:PALE,INK);offset+=take;if(offset<length)continued(title,cols);}i++;}
   if(total!=null){var lines=cellLines(cols,total,9,BOLD);float h=count(lines)*11+12;if(y-h<BOTTOM)continued(title,cols);draw(cols,lines,0,count(lines),h,9,11,BOLD,0xDDECE9,NAVY);}space(10);
  }
  public void close()throws IOException{if(out!=null)out.close();}
 }
}
