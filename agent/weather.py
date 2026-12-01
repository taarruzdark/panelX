"""Weather for the tablet's weather widget, from Open-Meteo (open data, no account or key).

Tablets never go online themselves: they ask this Mac, which asks Open-Meteo for the coordinates of the place the
widget shows and keeps the answer for 15 minutes. Nothing is requested unless a weather widget is on a page.
City search uses Open-Meteo's geocoding service with the name typed on the tablet.
"""
import json
import threading
import time
import urllib.parse
import urllib.request

FORECAST = "https://api.open-meteo.com/v1/forecast"
GEOCODING = "https://geocoding-api.open-meteo.com/v1/search"
AIR = "https://air-quality-api.open-meteo.com/v1/air-quality"
TTL, LIMIT = 15 * 60, 2_000_000
HOURS, DAYS = 12, 7


def _get(url, params, timeout=8):
    request = urllib.request.Request(f"{url}?{urllib.parse.urlencode(params)}", headers={"User-Agent": "Kumanda"})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        data = response.read(LIMIT + 1)
    if len(data) > LIMIT:
        raise ValueError("too large")
    return json.loads(data)


def coordinate(value, limit):
    try:
        number = float(value)
    except (TypeError, ValueError):
        return None
    return round(number, 3) if -limit <= number <= limit else None


class Weather:
    def __init__(self):
        self.lock = threading.Lock()
        self.cache = {}

    def forecast(self, lat, lon, unit="c"):
        """Current conditions, the next hours and the coming days; None when the service is unreachable."""
        lat, lon = coordinate(lat, 90), coordinate(lon, 180)
        unit = "f" if unit == "f" else "c"
        if lat is None or lon is None:
            raise ValueError("Geçersiz konum.")
        key = (lat, lon, unit)
        with self.lock:
            hit = self.cache.get(key)
            if hit and time.time() - hit[0] < TTL:
                return hit[1]
        try:
            raw = _get(FORECAST, {
                "latitude": lat, "longitude": lon, "timezone": "auto", "forecast_days": DAYS,
                "temperature_unit": "fahrenheit" if unit == "f" else "celsius", "wind_speed_unit": "kmh",
                "current": "temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,"
                           "is_day,precipitation",
                "hourly": "temperature_2m,weather_code,precipitation_probability,is_day",
                "daily": "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,"
                         "sunrise,sunset,uv_index_max",
            })
            data = shape(raw, unit)
        except (OSError, ValueError, KeyError, TypeError, IndexError):
            with self.lock:
                return hit[1] if hit else None  # an older answer beats none
        with self.lock:
            self.cache[key] = (time.time(), data)
            if len(self.cache) > 20:
                self.cache.pop(min(self.cache, key=lambda k: self.cache[k][0]))
        return data

    def air(self, lat, lon):
        """Current air quality (European and US AQI, particles, ozone, NO₂, UV) and today's AQI by hour."""
        lat, lon = coordinate(lat, 90), coordinate(lon, 180)
        if lat is None or lon is None:
            raise ValueError("Geçersiz konum.")
        key = ("air", lat, lon)
        with self.lock:
            hit = self.cache.get(key)
            if hit and time.time() - hit[0] < TTL:
                return hit[1]
        try:
            raw = _get(AIR, {"latitude": lat, "longitude": lon, "timezone": "auto", "forecast_days": 2,
                             "current": "european_aqi,us_aqi,pm2_5,pm10,ozone,nitrogen_dioxide,uv_index",
                             "hourly": "european_aqi"})
            current, hourly = raw["current"], raw["hourly"]
            now = current["time"][:13]
            start = next((i for i, stamp in enumerate(hourly["time"]) if stamp[:13] >= now), 0)
            data = {"updatedAt": int(time.time()), "time": current["time"][11:16],
                    "eaqi": current.get("european_aqi"), "usaqi": current.get("us_aqi"),
                    "pm25": current.get("pm2_5"), "pm10": current.get("pm10"), "o3": current.get("ozone"),
                    "no2": current.get("nitrogen_dioxide"), "uv": current.get("uv_index"),
                    "hours": [{"time": hourly["time"][i][11:16], "eaqi": hourly["european_aqi"][i]}
                              for i in range(start, min(start + 12, len(hourly["time"])))]}
        except (OSError, ValueError, KeyError, TypeError, IndexError):
            with self.lock:
                return hit[1] if hit else None
        with self.lock:
            self.cache[key] = (time.time(), data)
        return data

    def search(self, query, language="tr"):
        query = str(query or "").strip()[:80]
        if len(query) < 2:
            return []
        try:
            raw = _get(GEOCODING, {"name": query, "count": 6, "language": language[:2] or "en", "format": "json"})
        except (OSError, ValueError):
            return None
        places = []
        for item in raw.get("results") or []:
            name = str(item.get("name") or "")
            region = ", ".join(str(part) for part in (item.get("admin1"), item.get("country")) if part)
            places.append({"name": name, "region": region, "lat": item.get("latitude"), "lon": item.get("longitude")})
        return places


def shape(raw, unit):
    current, hourly, daily = raw["current"], raw["hourly"], raw["daily"]
    now = current["time"][:13]  # local "YYYY-MM-DDTHH"
    start = next((i for i, stamp in enumerate(hourly["time"]) if stamp[:13] >= now), 0)
    hours = [{"time": hourly["time"][i][11:16], "temp": hourly["temperature_2m"][i],
              "code": hourly["weather_code"][i], "day": bool(hourly["is_day"][i]),
              "rain": hourly["precipitation_probability"][i]}
             for i in range(start, min(start + HOURS, len(hourly["time"])))]
    days = [{"date": daily["time"][i], "code": daily["weather_code"][i], "max": daily["temperature_2m_max"][i],
             "min": daily["temperature_2m_min"][i], "rain": daily["precipitation_probability_max"][i],
             "sunrise": str(daily["sunrise"][i])[11:16], "sunset": str(daily["sunset"][i])[11:16],
             "uv": daily["uv_index_max"][i]}
            for i in range(len(daily["time"]))]
    return {"unit": "°F" if unit == "f" else "°C", "updatedAt": int(time.time()), "timezone": raw.get("timezone"),
            "current": {"temp": current["temperature_2m"], "feels": current["apparent_temperature"],
                        "humidity": current["relative_humidity_2m"], "wind": current["wind_speed_10m"],
                        "code": current["weather_code"], "day": bool(current["is_day"]),
                        "rain": current["precipitation"], "time": current["time"][11:16]},
            "hours": hours, "days": days}
