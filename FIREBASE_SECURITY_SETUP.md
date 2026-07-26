# Firebase security deployment checklist

## Firestore Rules
Deploy `firestore.rules` with the Firebase CLI or Firebase Console. The rules isolate every `/users/{uid}` subtree to the authenticated Firebase UID and deny all other paths.

## App Check
The Android client initializes the Play Integrity App Check provider after Firebase initialization. In Firebase Console:

1. Register the production Android app and its release signing SHA-256 certificate.
2. Enable **Play Integrity** for the Android app.
3. Monitor App Check metrics before enforcement.
4. Enable enforcement for **Cloud Firestore** after legitimate release traffic receives valid tokens.
5. Use the official debug provider/token only for local debug builds; never ship a debug token.

Client initialization alone does not enforce App Check. Enforcement must be enabled in Firebase Console.

## Sync behavior
- Uploads are committed in chunks of 450 operations, below Firestore's 500-write limit.
- Missing local records become cloud tombstones (`deletedAt`) rather than silently remaining active.
- A versioned manifest rejects uploads when the cloud snapshot is newer; the user must download first.
- Downloads apply tombstones locally and advance the device's last-seen cloud version.
- Private finance transactions are never uploaded.

## Operational monitoring
Create alerts for Firestore permission-denied spikes, App Check invalid-token traffic, sync timeout rates, and failed manifest-version conflicts.
