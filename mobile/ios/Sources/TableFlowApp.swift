import SwiftUI
import WebKit
@main struct TableFlowApp: App {
 var body: some Scene { WindowGroup { RootView() } }
}
private let host = "tableflow-java-v3-production.up.railway.app"
private let base = URL(string:"https://"+host+"/")!
private func allowed(_ url: URL) -> Bool { url.scheme == "https" && url.host == host && (url.port == nil || url.port == 443) }
struct RootView: View {
 @State private var current = base
 @State private var prompt = false
 @State private var link = ""
 @State private var error = false
 var body: some View {
  VStack(spacing:0) {
   HStack {
    Button("TableFlow"){current=base}.font(.headline)
    Spacer()
    Button("Open table QR link"){link="";prompt=true}.font(.subheadline)
   }.padding().foregroundStyle(.white).background(Color(red:0.13,green:0.11,blue:0.10))
   RestaurantWeb(url:current).frame(maxWidth:.infinity,maxHeight:.infinity)
  }.alert("Open table",isPresented:$prompt){TextField("Paste V3 table QR URL",text:$link).textInputAutocapitalization(.never).keyboardType(.URL);Button("Open"){if let u=URL(string:link.trimmingCharacters(in:.whitespacesAndNewlines)),allowed(u),u.path.hasPrefix("/t/"){current=u}else{error=true}};Button("Cancel",role:.cancel){}}
  .alert("Invalid TableFlow V3 link",isPresented:$error){Button("OK",role:.cancel){}}
 }
}
struct RestaurantWeb: UIViewRepresentable {
 let url:URL
 func makeCoordinator()->Coordinator{Coordinator()}
 func makeUIView(context:Context)->WKWebView{
  let config=WKWebViewConfiguration()
  let w=WKWebView(frame:.zero,configuration:config);w.navigationDelegate=context.coordinator
  context.coordinator.requested=url;w.load(URLRequest(url:url));return w
 }
 func updateUIView(_ w:WKWebView,context:Context){if context.coordinator.requested != url {context.coordinator.requested=url;w.load(URLRequest(url:url))}}
 class Coordinator:NSObject,WKNavigationDelegate{
  var requested:URL?
  func webView(_ webView:WKWebView,decidePolicyFor navigationAction:WKNavigationAction,decisionHandler:@escaping(WKNavigationActionPolicy)->Void){
   guard let u=navigationAction.request.url else{decisionHandler(.cancel);return}
   if navigationAction.targetFrame?.isMainFrame == false {decisionHandler(.allow);return}
   if allowed(u){if navigationAction.targetFrame==nil{webView.load(URLRequest(url:u));decisionHandler(.cancel)}else{decisionHandler(.allow)};return}
   if u.scheme=="upi"{UIApplication.shared.open(u)}
   decisionHandler(.cancel)
  }
 }
}
