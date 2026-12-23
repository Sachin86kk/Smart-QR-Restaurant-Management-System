package com.tableflow.mobile;
import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
public class MainActivity extends Activity {
 private static final String HOST="tableflow-java-v3-production.up.railway.app",BASE="https://"+HOST;
 private WebView web; private ValueCallback<Uri[]> upload;
 @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(Color.rgb(33,27,26));getWindow().setNavigationBarColor(Color.rgb(33,27,26));
 LinearLayout main=new LinearLayout(this);main.setOrientation(LinearLayout.VERTICAL);main.setBackgroundColor(Color.rgb(249,245,239));main.setFitsSystemWindows(true);
 LinearLayout bar=new LinearLayout(this);bar.setPadding(12,8,12,8);bar.setGravity(Gravity.CENTER_VERTICAL);
 Button home=new Button(this);home.setText("TableFlow");home.setOnClickListener(v->web.loadUrl(BASE+"/"));bar.addView(home);
 Button qr=new Button(this);qr.setText("Open table QR link");qr.setOnClickListener(v->paste());bar.addView(qr);
 main.addView(bar);web=new WebView(this);main.addView(web,new LinearLayout.LayoutParams(-1,0,1));setContentView(main);
 WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);
 CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
 web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){if(!req.isForMainFrame())return false;Uri uri=req.getUrl();if(allowed(uri))return false;if("upi".equalsIgnoreCase(uri.getScheme())){try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception ex){Toast.makeText(MainActivity.this,"No UPI app installed",Toast.LENGTH_SHORT).show();}}return true;}});
 web.setWebChromeClient(new WebChromeClient(){@Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> callback,FileChooserParams params){if(upload!=null)upload.onReceiveValue(null);upload=callback;try{startActivityForResult(params.createIntent(),41);return true;}catch(Exception e){upload=null;callback.onReceiveValue(null);return false;}}});
 web.loadUrl(BASE+"/");}
 private boolean allowed(Uri u){return "https".equalsIgnoreCase(u.getScheme())&&HOST.equalsIgnoreCase(u.getHost())&&(u.getPort()==-1||u.getPort()==443);}
 private void paste(){EditText input=new EditText(this);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);input.setHint("Paste a V3 table QR URL");new AlertDialog.Builder(this).setTitle("Open table").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Open",(d,w)->{Uri u=Uri.parse(input.getText().toString().trim());if(allowed(u)&&u.getPath()!=null&&u.getPath().startsWith("/t/"))web.loadUrl(u.toString());else Toast.makeText(this,"Invalid TableFlow V3 table link",Toast.LENGTH_LONG).show();}).show();}
 @Override protected void onActivityResult(int req,int result,Intent intent){super.onActivityResult(req,result,intent);if(req==41&&upload!=null){upload.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,intent));upload=null;}}
 @Override public void onBackPressed(){if(web.canGoBack())web.goBack();else super.onBackPressed();}
}
