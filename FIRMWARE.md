# Bold 9900 firmware notes for app developers

The owner reported OS 7.1 build 432. The local copies inspected were a 9900 simulator image (7.1.0.318), a 9900 loader extraction (7.1.0.1098) and, for comparison only, 9930 specimens (7.1.0.1066). These are static observations. Module presence alone cannot establish that an unsigned application can call a particular API on another build.

| Evidence | Use in BoldMail 0.2.1 |
| --- | --- |
| Both 9900 versions of net_rim_bb_messaging define find-field-searchbox, messagelist-flag-field, one-line fields and two-line fields. | Offer local page search, unread and starred filters, and a flag drawn from the existing IMAP FLAGS response. No additional downloads or Gmail writes. |
| Both 9900 images include net_rim_pdap. The public Java ME PIM API supports named contact lists. | Offer a read-only list selector, retaining default access when enumeration fails. Check the dependency in the shipped JAD. |
| The simulator includes net_rim_font_emoji. The 1098 CJK.alx lists a BlackBerry Bitmap Emoji Font Library as part of Japanese language support. The separate font COD was absent from the inspected 1098 extraction. | Show sample glyphs in Settings so the user can check the actual font. Preserve Unicode on the wire and retain the optional named fallback. A missing separate COD does not prove a lack of emoji support. |
| Both 9900 net_rim_cldc modules reference file:///store/home/user/documents/ and file:///SDCard/BlackBerry/documents/. | The existing export folders under these two storage roots remain unchanged. Preserve existing files on upgrades. |
| The SDK contains EmailAddressEditField. | Use the native field for account and recipient entry. It supports the BlackBerry space-to-address shortcut. |

## Hardware checklist

1. Try an address with a plus tag and the native space entry shortcut. Open Contacts from Compose. If multiple lists appear, search the same name separately in each. Deny access once and check that manual entry still works.
2. Open a page with starred and unread mail. Search for a sender and check the starred filter. Open a result and press Back twice. Check the original list position and Gmail flags.
3. Inspect the Settings emoji sample and send yourself a short UTF-8 test if desired. Verify phone and SD card exports separately. Confirm files appear in the chosen BoldMail folder.

## References

[BlackBerry EmailAddressEditField API](https://nikita36078.github.io/J2ME_Docs/docs/BlackBerry_API_7_1_0/net/rim/device/api/ui/component/EmailAddressEditField.html) · [Java ME PIM on BlackBerry](https://nikita36078.github.io/J2ME_Docs/docs/BlackBerry_API_7_1_0/javax/microedition/pim/PIM.html) · [9930 research archive](https://github.com/stanw47/Blackberry-9930-Research)

The app uses public SDK interfaces. No extracted firmware code, fonts, icons or system modules are included.
