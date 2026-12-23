package com.tableflow;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import static com.tableflow.SessionSecurity.*;
@Component
public class DemoSeed implements ApplicationRunner {
 private final RestaurantRepository db;
 @Value("${tableflow.seed}") boolean seed;
 DemoSeed(RestaurantRepository db){this.db=db;}
 @Override @Transactional public void run(ApplicationArguments args){
 db.lockWrites();if(!seed||db.one("SELECT value FROM meta WHERE key='seeded'")!=null)return;
 if(db.one("SELECT role FROM users LIMIT 1")!=null)throw new IllegalStateException("Nonempty database without seed marker; disable demo seed for import");
 for(String role:new String[]{"admin","kitchen","waiter"}){String p=System.getenv(role.toUpperCase(java.util.Locale.ROOT)+"_PASSWORD");if(p==null||p.length()<12)throw new IllegalStateException("Set "+role.toUpperCase(java.util.Locale.ROOT)+"_PASSWORD (12+ characters) before seeding");String s=salt();db.exec("INSERT INTO users VALUES(?,?,?)",role,s,hash(p,s));}
 for(int i=1;i<=6;i++)db.exec("INSERT INTO tables(label,token) VALUES(?,?)",String.format("Table %02d",i),token());
 Object[][] ingredients={{"Paneer","kg",12,2},{"Rice","kg",20,4},{"Chicken","kg",15,3},{"Flour","kg",15,3},{"Vegetables","kg",18,3},{"Milk","L",10,2},{"Coffee","kg",3,.5},{"Soft drink","bottle",48,10},{"Cooking oil","L",8,2}};
 long[] ids=new long[ingredients.length];for(int i=0;i<ids.length;i++)ids[i]=db.id("INSERT INTO ingredients(name,unit,stock,threshold) VALUES(?,?,?,?)",ingredients[i]);
 Object[][] dishes={{"Paneer Tikka","Starters","Smoky tandoori paneer, mint chutney",24900,1,"🧀"},{"Crispy Veg Spring Rolls","Starters","Golden rolls with sweet chilli dip",17900,1,"🥟"},{"Butter Chicken","Mains","Creamy tomato gravy, tender chicken",34900,0,"🍗"},{"Paneer Butter Masala","Mains","Rich creamy tomato gravy",28900,1,"🍛"},{"Chicken Biryani","Mains","Fragrant basmati and aromatic spices",29900,0,"🍚"},{"Veg Fried Rice","Mains","Wok-tossed rice and fresh vegetables",19900,1,"🥗"},{"Butter Naan","Breads","Soft tandoor-baked bread",5900,1,"🫓"},{"Cold Coffee","Drinks","Chilled creamy coffee",13900,1,"☕"},{"Soft Drink","Drinks","Chilled bottled beverage",5900,1,"🥤"}};
 double[][][] recipes={{{0,.2},{4,.08},{8,.025}},{{3,.12},{4,.15},{8,.04}},{{2,.25},{5,.08},{8,.03}},{{0,.2},{5,.08},{8,.03}},{{1,.22},{2,.2},{8,.03}},{{1,.2},{4,.15},{8,.03}},{{3,.1},{5,.02}},{{5,.25},{6,.02}},{{7,1}}};
 for(int i=0;i<dishes.length;i++){long mid=db.id("INSERT INTO menu(name,category,description,price,veg,emoji) VALUES(?,?,?,?,?,?)",dishes[i]);for(double[] r:recipes[i])db.exec("INSERT INTO recipes VALUES(?,?,?)",mid,ids[(int)r[0]],java.math.BigDecimal.valueOf(r[1]));}
 db.exec("INSERT INTO meta VALUES('seeded','1')");
 }
}
