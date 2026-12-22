import UIKit
import BackgroundTasks
import ComposeApp

/// Manages iOS Background App Refresh and syncs with KMP `SyncWorker`.
class BackgroundSyncManager {
    static let shared = BackgroundSyncManager()
    private let syncTaskIdentifier = "com.kmp.base.backgroundSync"

    func register() {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: syncTaskIdentifier, using: nil) { task in
            self.handleAppRefresh(task: task as! BGAppRefreshTask)
        }
    }

    func scheduleAppRefresh() {
        let request = BGAppRefreshTaskRequest(identifier: syncTaskIdentifier)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 15 * 60) // 15 minutes minimum
        do {
            try BGTaskScheduler.shared.submit(request)
        } catch {
            NSLog("Could not schedule app refresh: %@", error.localizedDescription)
        }
    }

    private func handleAppRefresh(task: BGAppRefreshTask) {
        scheduleAppRefresh() // Schedule next fetch
        
        // Waits for the shared code to finish initialising: when iOS launches the app straight
        // into this task, reading WorkerDependencies' properties directly could run before
        // initialisation and terminate the app with an uncaught Kotlin exception.
        let job = WorkerDependencies.shared.startBackgroundSync { success in
            task.setTaskCompleted(success: success.boolValue)
        }

        task.expirationHandler = {
            job.cancel(cause: nil)
        }
    }
}
