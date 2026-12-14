# Optional Wut Cloud execution

WutOS 0.1 runs its built-in features locally. The launcher does not contain a cloud client, credentials, a network transport or a background sync service. This host-tested policy lives outside the APK. No remote execution or cloud storage service is offered yet.

`CloudPolicy` defines browser, application, remote desktop and file transfer capabilities. A future separate client can use it to make a decision for one operation.

1. Keep the user's local choice local. Check whether the local implementation exists. Report unsupported operations directly.
2. An explicit request to use a provider must first bind to an authenticated session and its supported capabilities. Replace the session on account, endpoint or permission changes. There is no provider registry in the launcher today.
3. Create one request for one immutable operation. Show the selected destination, the exact inputs, the purpose, retention and any costs. Never attach credentials, keyboard history, notifications, lock data or unrelated files. File access must derive from an explicit selection.
4. After affirmative confirmation call `approve` with a monotonic time. At dispatch call `claim` with the live session and the same clock. Only `REMOTE` permits a transfer. This decision can be obtained once within 60 seconds. Cancellation, expiry, a replaced session and a second claim close that path. A changed input or retry needs a new request and fresh consent.
5. The future client must independently enforce provider authentication, transport security, payload scope, cancellation of in-flight work and remote deletion. A policy object alone cannot provide those guarantees. An outage must leave Home, Files and lock previews usable.

The Java host test in `tests/tools/CloudPolicyTest.java` covers session replacement, denial, unavailable providers, timing and two concurrent claims. Run `scripts/test.sh`.
