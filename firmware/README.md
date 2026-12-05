# Thermostat firmware (ESPHome)

Validated with `esphome config` on ESPHome 2026.11.1 (all six files). Not yet compiled here,
because the cloud sandbox can't download the ESP32 toolchain, so the first compile happens on
your machine. Full instructions are in the project doc, section "Build guide".

| File | What it is | Flash it when |
|---|---|---|
| `secrets.yaml` | Wi-Fi and key placeholders. Fill in, keep private | First, once |
| `common.yaml` | Board, Wi-Fi, HA link, OTA. Included by all others | Never on its own |
| `01-board-check.yaml` | Blinks the LED, joins Wi-Fi | Bare DevKit on USB |
| `02-display-sensor.yaml` | OLED + SHT30 on I2C (GPIO25/26) | OLED, then SHT30 wired |
| `03-knob.yaml` | KY-040 on GPIO32/33/27 | Knob wired |
| `04-boiler-read.yaml` | OpenTherm read-only: no heating requested | Shield wired to the boiler cable |
| `05-boiler-manual.yaml` | Manual flow-setpoint slider in HA | After stage 4 passes |
| `thermostat.yaml` | Final firmware: median, PID + weather curve, schedule, UI | Everything on the perfboard |
| `home-assistant/` | Outdoor-temperature template sensor and a dashboard card | After adopting the device |

Stages 1–5 all use the device name `thermostat-test`; the final one is `thermostat`, so it shows
up as a new device in Home Assistant (delete the test device then).

How to flash:
1. ESPHome Device Builder (HA add-on) > New device > skip > it creates a key; copy that key into
   `secrets.yaml` as `api_key`, or generate one at esphome.io/components/api.
2. Upload these files into the add-on's config folder (`/config/esphome/`), e.g. with the
   File editor or Samba add-on. Or install ESPHome on your Mac: `pip install esphome` and run
   `esphome run 01-board-check.yaml` from this folder with the DevKit on USB.
3. First flash is over USB (Chrome/Edge, or `esphome run`). After that, updates go over Wi-Fi.
