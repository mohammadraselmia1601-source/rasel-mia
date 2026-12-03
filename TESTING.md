# Midea AC Remote — Protocol & Hardware Testing Guide

## 1. Protocol Research Summary (`YKR-T/111E`)
- **Primary Profile (`YKR_T_111E`):** Physical `YKR-T/111E` remotes map to the **AUX / Electra 104-bit (`ELECTRA_AC`)** protocol (`13` bytes, LSB-first per byte, `38 kHz` carrier, `9166 µs / 4470 µs` header, `646 µs` mark, `1647 µs` / `547 µs` spaces, additive byte checksum in `Byte[12]`).
- **Alternative Profiles Included:**
  - `MIDEA_48`: Genuine Midea 48-bit state protocol (`IRMideaAC`) with bit-reversed complement checksum, native ON/OFF half-hour timers, and dedicated special toggle commands (`SwingV`, `Turbo`, `Eco`, `LED`, `Self Clean`).
  - `COOLIX_24`: Legacy Midea OEM 24-bit byte-complemented protocol (`IRCoolixAC`).
- **Unconfirmed Features:** Sleep, Health/Ionizer, and native IR timer bits are not confirmed in public `ELECTRA_AC` documentation and are therefore not faked on `YKR_T_111E`.

## 2. Automated Verification
Run the unit and Robolectric UI test suite:
```bash
gradle :app:testDebugUnitTest
```
- `IrProtocolEngineTest`: Verifies exact byte layouts, pulse counts, positive timings, and checksums across all three protocols.
- `ExampleRobolectricTest`: Verifies missing-IR hardware warning (`ENCODED_ONLY`), live `TRANSMITTED` state transitions, temperature bounds, mode selection, and verification checklist isolation.

## 3. Physical Midea AC Verification Workflow
1. Open the **Settings** tab to inspect `FEATURE_CONSUMER_IR`, `hasIrEmitter()`, and supported carrier frequencies.
2. Open the **Protocol** tab and aim your phone's IR blaster at the indoor AC unit.
3. Tap **Probe ON 24°C** and **Probe OFF** across `YKR-T/111E`, `Midea 48-bit`, and `Coolix 24-bit` to confirm which protocol your indoor unit accepts, then tap **Use** to activate it.
4. Test each command (`Power ON`, `Power OFF`, `Temp +/-`, `AUTO`, `COOL`, `DRY`, `FAN`, `HEAT`, `Fan Speed`, `Swing`, `LED`, `Turbo/Eco`, `Timer`) and mark **Verified on AC** only when the physical AC unit responds.
