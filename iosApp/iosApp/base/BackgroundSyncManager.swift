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
            print("Could not schedule app refresh: \(error)")
        }
    }

    private func handleAppRefresh(task: BGAppRefreshTask) {
        scheduleAppRefresh() // Schedule next fetch
        
        let worker = WorkerDependencies.shared.syncWorker
        let dataSource = WorkerDependencies.shared.outboxDataSource
        
        let job = worker.startBackgroundSync(dataSource: dataSource) { result in
            let success = result.isFullSuccess
            task.setTaskCompleted(success: success)
        }

        task.expirationHandler = {
            job.cancel(cause: nil)
        }
    }
}
