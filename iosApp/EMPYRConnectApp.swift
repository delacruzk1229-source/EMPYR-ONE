import SwiftUI
import UIKit
import EmpyrShared

@main
struct EMPYRConnectApp: App {
    var body: some Scene {
        WindowGroup {
            SharedComposeView()
                .ignoresSafeArea()
        }
    }
}

struct SharedComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
