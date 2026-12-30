# Remaining owner-only Play Console actions

Everything below requires the owner's Google account, payment, identity verification, or a real
device. None of these can be completed locally or by CI without publishing credentials.

1. Create the Play Console account and finish identity/address verification.
2. Recruit 15–20 closed testers (at least 12 must remain opted in for 14 continuous days).
3. Capture 4–6 portrait phone screenshots on a real device (see `store/listing.md`).
4. Back up the upload keystore privately; keep `keystore/`, `signing.properties`, and secrets
   out of git. Add the four Android signing secrets in GitHub repository settings if not present.
5. Create the app in Play Console with package `com.pulsenews.reader`, name "Pulse News", free.
6. Upload the signed AAB from the GitHub Release (or CI artifact) to Internal testing first.
7. Promote to Closed testing, invite testers, and wait the required 14-day/12-tester period.
8. Complete content-rating, target-audience, ads, app-access, and Data safety declarations using
   `docs/data-safety.md`.
9. Apply for production access, pass review, and roll out in stages (for example 20% → 100%).
10. After launch: monitor Android vitals/crash reports, answer reviews, and bump `versionCode`
    for each release (the release workflow already does this when the current tag exists).
