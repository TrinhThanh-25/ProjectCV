# Domain glossary

A multi-vendor marketplace: many sellers' shops on one platform. Use these terms in code, tests, issues and docs.

| Term | Meaning | Avoid |
|---|---|---|
| **User** | One account. Holds one or more roles: `BUYER`, `SELLER`, `ADMIN`. | Customer account, seller account (as separate account types) |
| **Buyer** | Every User, in the role of purchaser. Every User holds `BUYER` from registration. | Customer |
| **Seller** | A user granted the `SELLER` role through seller registration. Owns at most one Shop. | Vendor (as a separate account) |
| **Seller registration** | The self-service call by which an authenticated user is granted `SELLER`. | Seller application, seller approval |
| **Admin** | Platform operator, holding the `ADMIN` role. No API call grants it: the platform's operator names the first Admins. | |
| **Session** | One sign-in by a User on one device, which lasts until it is logged out, expires or is revoked. | Login (as a noun), device, token family |
| **Refresh token** | The opaque, single-use credential that keeps a Session going. Using it swaps it for a new one. | Token family, remember-me token |
| **Reuse detection** | A Refresh token presented a second time revokes its whole Session. | Replay protection |
| **Logout** | A User ending their current Session. | Sign-out (as a separate concept) |
| **Login lockout** | A User being blocked from any action that checks their password, after repeated wrong passwords. It ends after a fixed wait or with a Password reset, and is not an Account status. | Ban, suspension (those are Account status) |
| **Account status** | Whether a User may sign in: `ACTIVE` or `SUSPENDED`. Only an Admin changes it, and for now only by hand: the suspend and reinstate endpoints wait for the admin features. | Ban flag, banned, deactivated |
| **Suspension** | An Admin blocking a User from signing in, with a reason only Admins see. It ends every Session and can always be undone by Reinstatement. It has no effect on the User's Shop, Orders or Reviews by itself. | Ban, block, deactivation |
| **Reinstatement** | An Admin lifting a Suspension, which makes the User `ACTIVE` again. The User signs in afresh, since their old Sessions stay ended. | Unban, unblock |
| **Email verification** | A signed-in User proving they own their email by entering a Verification code. A User without it can't check out or become a Seller. | Activation, email confirmation |
| **Verification code** | The short-lived 6-digit code emailed for Email verification, or to the Pending email for an Email change. Only the newest one a User was sent for each purpose is valid. | OTP, verification token, verification link |
| **Password reset** | A signed-out User setting a new password through a Reset link. It ends every Session and counts as Email verification. A User who has no password sets their first one this way. | Forgot password (as a noun), password recovery |
| **Google sign-in** | A User signing in with their Google account instead of a password. It opens a Session like a login. It creates the User if none exists, and counts as Email verification. | Social login, OAuth login |
| **Linked Google account** | The one Google account tied to a User. Google sign-in recognises it from then on, even if either side's email changes. | Social account, provider account |
| **Reset link** | The single-use, short-lived link emailed for a Password reset. Only the newest one a User was sent is valid. | Reset token (in UI or docs), magic link |
| **Profile** | What a User shows about themselves: their display name and Avatar. The email is not part of it, since it changes only through an Email change. | Account details, user info |
| **Avatar** | The one confirmed Image a User picked to stand for them on their Profile. Replacing or removing it leaves the old Image in place. | Profile picture, photo |
| **Email change** | A signed-in User moving their account to a new email address. They confirm it with their password, and it takes effect only once they prove they own the new address with a Verification code. Until then, the old address stays in use. Taking effect counts as Email verification, keeps every Session, and tells the old address. | Email update |
| **Pending email** | The new address of an Email change that hasn't been proven yet. It can't be used to sign in, and it isn't the User's email until it is proven. A User has at most one: a new Email change replaces it, and it lapses with its Verification code or when a Password reset, a password change or a Google takeover clears it. | Unconfirmed email, new email |
| **Address** | A delivery destination a User keeps for checkout: recipient name, phone and one free-text address line. An Order keeps its own copy, so editing or deleting an Address never changes a placed Order. | Shipping address (for the saved entry), location |
| **Default address** | The one Address checkout preselects. A User with any Address always has exactly one: the first is the default, choosing another replaces it, and deleting it passes the role to the newest remaining Address. | Primary address |
| **Recipient directory** | The platform's own list of who can be emailed, kept up to date as Users change. | Contacts, mailing list |
| **Shop** | A Seller's storefront on the platform, owned by that one Seller (its owner). Owns Products. An Admin may put it under Shop suspension. There is no approval step. A Shop is visible to buyers only while it is active and has at least one active Product; visibility is not a status. | Store, vendor, shop member |
| **Slug** | The readable address of a Shop's or a Product's public page, made from its name when it is created. It never changes, even when the name does. | Handle, permalink |
| **Shop deactivation** | A Seller pausing their own Shop: hidden from Buyers and unable to sell until the Seller reactivates it. Distinct from Shop suspension, which only an Admin can lift. | Shop closure, shop suspension (when the Seller did it) |
| **Shop suspension** | An Admin hiding a Shop from Buyers and blocking its selling. It has no effect on the owner's account, and an Admin can lift it. | Suspension (alone, which is for a User), shop ban, shop closure |
| **Category** | A node in the platform-wide category tree. Each Product belongs to one leaf Category. | |
| **Product** | A sellable item listed by one Shop. It is `HIDDEN` until its Seller publishes it, `ACTIVE` while listed, and `ARCHIVED` once retired for good. A Product never published is simply hidden. An `ACTIVE` Product always has at least one Variant and one Image. It is visible to Buyers only while it is `ACTIVE` and its Shop is active; a sold-out Product stays visible. | Draft (as a status), listing |
| **Publishing** | A Seller making a Product `ACTIVE`. The first time sets its first publication time. | Listing, going live |
| **Variant** | A purchasable combination of option values of a Product (e.g. red / M). Stock and price are per Variant. It may have one Image of its own, apart from its Product's Images. | SKU (as an entity name) |
| **Option / Option value** | A variant dimension (colour) and one of its values (red). | Attribute (for variant dimensions) |
| **Stock** | A Variant's available quantity (for sale) and reserved quantity (held by Reservations). | Inventory (for the quantity) |
| **On-hand quantity** | How many units of a Variant the Seller has: available plus reserved. The Seller sets it, never available or reserved directly. | Stock level, inventory count |
| **Reservation** | Stock held for one Order from checkout until the Order ships, when it leaves the On-hand quantity, or until the Order is cancelled or expires, when it returns to available. | Hold, lock |
| **Cart** | A buyer's pending items, shown grouped by Shop. | Basket |
| **Cart item** | One Variant in a Cart, with its quantity and whether it is selected. Only selected items go to checkout; the rest stay. An item whose Product, Shop or Stock no longer allows buying stays in the Cart, marked unpurchasable, until the Buyer removes it. | Cart line, cart entry |
| **Checkout** | One buyer purchase. It holds the total Payment and any platform voucher, and splits into one Order per Shop. | Parent order, order group |
| **Buy now** | A Checkout of one Variant and quantity, started from a Product page without the Cart. The Cart is never read or changed by it. | Direct checkout, express checkout |
| **Order** | One Shop's part of a Checkout. Has its own lifecycle, cancellation and refund. | Sub-order |
| **Order item** | One Variant in an Order, with its quantity and the price paid. | Line item, order line |
| **Order confirmation** | A Seller accepting an Order for fulfilment. The Order awaits it from checkout for COD, or once its Payment succeeds for MoMo. Until it happens the Buyer may cancel. | Confirm (alone, for an Order), order acceptance |
| **Payment** | Money for a Checkout, through COD or MoMo. It has one line per Order. | Transaction (ambiguous with DB transactions) |
| **Payment attempt** | One try at paying a MoMo Payment. After a failed attempt the buyer may start another until the Checkout expires. | Retry payment (as an entity) |
| **Checkout expiry** | An unpaid MoMo Checkout lapsing after its payment timeout. Its Orders end as expired, never as cancelled, and their Reservations and voucher usage are released. A Seller never sees an Order that was not paid. | Timeout (as a noun) |
| **Cancellation** | Ending one Order before it ships, by its Buyer (until Order confirmation) or its Seller (until shipping), with a reason chosen from a fixed list. It releases that Order's Reservations and shop voucher usage. An Order ending through Checkout expiry is not cancelled. | Void |
| **Refund** | Money returned through MoMo for one cancelled Order of a paid Payment. It belongs to the Payment: the Order stays cancelled whatever the Refund's outcome. | Chargeback |
| **Shipping** | A Seller handing a confirmed Order to a carrier, optionally with the carrier's name and a tracking number. Its Reservations leave the On-hand quantity, and it can no longer be cancelled. | Dispatch, fulfilment |
| **Confirm receipt** | A Buyer stating they received an Order, which completes it. It stands in for delivery confirmation, since there is no carrier. | Mark delivered |
| **Auto-completion** | The platform completing a shipped Order whose Buyer has not confirmed receipt, a fixed number of days after Shipping. | Auto-confirm |
| **IPN** | MoMo's server-to-server payment notification (webhook). | Callback (when the webhook is meant) |
| **Voucher** | A discount code with redemption rules and usage limits. It is either a Platform voucher or a Shop voucher. | Coupon |
| **Platform voucher** | A Voucher the platform issues, applied to a whole Checkout. It is either global (every Buyer has it) or code-only (a Buyer must Claim it). | Global coupon |
| **Shop voucher** | A Voucher a Seller issues for their own Shop, applied to that Shop's Order. | Seller coupon |
| **Voucher wallet** | The platform vouchers a buyer may apply: every global voucher plus the code-only ones they have claimed. | Allocation |
| **Claim** | A buyer adding a code-only platform voucher to their wallet by entering its code. | Redeem (that is Redemption) |
| **Redemption** | One use of a Voucher by a User. | |
| **Platform discount share** | The part of a Checkout's platform voucher discount that one Order carries, split by the Orders' amounts. A cancelled Order's share is not handed back. | Allocation (that is the old per-user quantity) |
| **Review** | A Buyer's rating and optional text and images for one Order item of a completed Order. The Buyer may edit it until the Review window closes, and can't delete it. (Planned) An Admin may hide one, which removes it from public lists and ratings. | |
| **Pending review** | An Order item of a completed Order its Buyer hasn't reviewed while the Review window is open. | Unreviewed order |
| **Review window** | The 30 days after an Order's completion during which its Buyer may write and edit Reviews of its Order items. | Review deadline, review period |
| **Product rating** | The mean of a Product's Reviews, with how many there are. | Score, stars |
| **Shop rating** | The mean of every Review of the Shop's Products, not a mean of the Product ratings. | Score, stars |
| **Wishlist** | The Products a Buyer saved to come back to, each at most once. A saved Product that is hidden, archived, sold out, or whose Shop is no longer active stays on it, marked unpurchasable, until the Buyer removes it. | Favourites, saved products |
| **Follow** | A Buyer following a Shop. A Seller can't follow their own Shop. While the Shop isn't active, its Follows are kept but not shown. | Subscription |
| **Follower count** | How many Follows a Shop has, shown on its page. | Followers (as a number), fan count |
| **Followed-shops feed** | The newest Products from the Shops a Buyer follows. | Following timeline |
| **Image** | A picture a User uploaded. It is `PENDING` until its uploader Confirms it, and `CONFIRMED` afterwards. Only a confirmed Image can be used elsewhere, and only by its uploader. A confirmed Image is never deleted. An Image has no purpose: an avatar, a product photo and a review photo are all just Images. | Upload, asset, media file, attachment |
| **Confirm** | The uploader declaring their upload finished, after which the platform checks the picture and makes it a confirmed Image. A `PENDING` Image that is never confirmed is discarded. | Complete, finalize, commit; Confirm (for an Order: that is Order confirmation) |
