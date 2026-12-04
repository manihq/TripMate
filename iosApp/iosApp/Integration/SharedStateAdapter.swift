import Foundation
import Shared

/// Bridges Kotlin `Flow`s to Swift concurrency.
///
/// Kotlin/Native exports `Flow` as an opaque protocol that Swift cannot iterate, so the shared module wraps
/// each flow in a `FlowWrapper` with a callback-based `subscribe` that returns a `Cancellable`. This adapter
/// turns that into an `AsyncThrowingStream`:
///
/// * values are delivered on the main thread (the Kotlin side collects on `Dispatchers.Main`);
/// * when the consuming Swift task is cancelled — for example when a SwiftUI `.task` ends because the view
///   disappeared — `onTermination` cancels the Kotlin coroutine, so no subscription outlives its view.
enum SharedStateAdapter {

    static func stream<T: AnyObject>(_ flow: FlowWrapper<T>) -> AsyncThrowingStream<T, Error> {
        AsyncThrowingStream { continuation in
            let subscription = flow.subscribe(
                onEach: { value in continuation.yield(value) },
                onError: { error in continuation.finish(throwing: SharedErrorMapper.map(error)) }
            )
            continuation.onTermination = { _ in subscription.cancel() }
        }
    }

    static func stream<T: AnyObject>(_ flow: NullableFlowWrapper<T>) -> AsyncThrowingStream<T?, Error> {
        AsyncThrowingStream { continuation in
            let subscription = flow.subscribe(
                onEach: { value in continuation.yield(value) },
                onError: { error in continuation.finish(throwing: SharedErrorMapper.map(error)) }
            )
            continuation.onTermination = { _ in subscription.cancel() }
        }
    }

    /// Kotlin `List<T>` arrives as `NSArray`; this casts each emission to a typed Swift array.
    static func listStream<T>(_ flow: FlowWrapper<NSArray>, of type: T.Type = T.self) -> AsyncThrowingStream<[T], Error> {
        AsyncThrowingStream { continuation in
            let subscription = flow.subscribe(
                onEach: { array in continuation.yield(array.compactMap { $0 as? T }) },
                onError: { error in continuation.finish(throwing: SharedErrorMapper.map(error)) }
            )
            continuation.onTermination = { _ in subscription.cancel() }
        }
    }
}
