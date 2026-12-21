# SafeRoom — AdMob guide (ads, later)

SafeRoom is prepared for ads but ships with **no real ad and no ad-network ID**:
- Banner slot at the bottom of the main screen (empty, zero height today).
- `maybeShowInterstitialAd()` hook for a natural break, e.g. after a scan.
- Manifest comments mark where the AdMob APPLICATION_ID and AD_ID permission go.

## How monetisation works, simply
1. Create a free **Google AdMob** account (admob.google.com) with the same
   Google account as the Play developer account. AdMob is Google's ad network:
   advertisers pay Google, Google shows their ads in your app and shares the
   revenue with you (roughly 68% for banners/interstitials).
2. In AdMob, declare the app (link it to its Play Store listing once published)
   and create ad units: one **banner**, one **interstitial**. Each unit gives an
   ID like `ca-app-pub-XXXX/YYYY`. These IDs are yours and must never be shared
   as someone else's; clicking your own ads is forbidden and gets accounts banned.
3. Add the Google Mobile Ads SDK, put your APPLICATION_ID in the manifest and
   your unit IDs in the two prepared slots, declare "Contains ads" on Play,
   update the privacy policy + Data Safety (advertising ID), and add a consent
   form (UMP) for Europe.
4. Revenue depends on users, country and ad format: a banner earns little,
   an interstitial earns more. Payment is monthly by bank transfer once the
   balance reaches the threshold (about €70 / $100), after identity and tax
   information are validated in AdMob.
5. To be accepted and stay accepted: publish a policy-compliant app (no
   deceptive claims — SafeRoom's honest limits help), a public privacy policy
   URL, accurate Data Safety, no invalid traffic, no incentivised clicks.

Realistic expectation: ads only pay meaningfully with thousands of regular
users. SafeRoom free + ads is a long-term volume play, not instant income.
