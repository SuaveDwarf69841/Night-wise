# Nightwise for Android

A sleep and circadian-rhythm app that learns your body clock as you add nights.

## Features

- **Alarm clock (Alarms tab):**
  - **Alarms:** as many as you like, each with repeat days, a label, and on/off switches.
  - **Snooze:** off, 5, 9 or 15 minutes.
  - **Sound:** gentle rising (with a sunrise screen) or full volume, with or without vibration.
  - **Turning it off:** optionally solve 1 or 3 sums before it stops.
  - **Smart wake window:** with sleep tracking on, it rings up to 15, 30 or 45 minutes early, at a light moment.
  - **Follow my plan:** the alarm moves with your body clock's ideal wake time.
  - **Reliability:** alarms ring whether or not tracking is on, survive restarts, and go quiet after 15 minutes if nobody answers.
  - **Your own sound:** pick any alarm or ringtone sound on your phone for each alarm.
  - **Skip next:** skip just the next ring of a repeating alarm.
  - **Bed-by time:** each alarm shows when to go to bed to get your sleep need before it.
  - **Upcoming alarm notice:** an hour before, with a "Dismiss now" button.
  - **More ways to turn it off:** shake the phone 30 times, or type a wake-up phrase.
  - **Wake-up check:** 5 minutes after you turn it off it asks if you're up, and rings again if you don't answer.
  - **Widget:** shows your next alarm.
  - **Reliability checklist (Alarms tab):** checks exact alarms, notifications, full-screen alarms and battery saving, with a Fix button for each.
- **Setup quiz:** 4 questions (alarm time, free-day sleep and wake times, how much sleep feels best) give the plan a head start before you've logged any nights.
- **Sleep tracking with your phone's motion sensor.** Put the phone on the mattress and it records movement through the night, showing still (deep), light and restless sleep. Time to fall asleep and night-time wakings are filled in for you.
- **Smart alarm.** Set a latest wake-up time and a 15, 30 or 45 minute window. The alarm rings during light sleep inside that window, with a sound that gets louder slowly. It works on the lock screen and has Snooze (9 min) and "I'm up" buttons.
- **Bedtime reminder.** A notification before tonight's target bedtime. The time updates as the plan adapts to you.
- **Adaptive plan:**
  - body-clock type (chronotype, worked out the Munich way)
  - your personal sleep need
  - sleep debt over the last 14 days
  - a step-by-step bedtime shift, 20 minutes at a time
  - today's predicted energy curve, tuned to your energy check-ins
- **Sleep notes.** Shows how caffeine, alcohol, exercise and other notes change how fast you fall asleep, how long you sleep and how your next day goes.
- **Health Connect:**
  - Imports sleep from Samsung Health, Fitbit, Pixel Watch, Oura, Garmin and other apps that share with Health Connect, including sleep stages, going as far back as Health Connect allows.
  - Can also save the nights you track in Nightwise back to Health Connect.
- **Today's timing:**
  - a caffeine cut-off that moves earlier if your own data shows caffeine hurts your sleep
  - when to get bright light and when to dim the lights, depending on whether your plan is shifting earlier, later or holding
  - your melatonin window
  - an optional morning-light reminder
- **Shift planner:** a day-by-day plan to move to a new wake time, or to prepare for and recover from flying across time zones, with light timing for each day.
- **Wind-down routine:** a checklist you can edit, with streaks. Nights where you did the routine are compared with nights where you didn't, so you can see whether it helps you.
- **Bedtime sounds:** pink, brown and white noise, rain and ocean, all generated on the phone (nothing to download), with a sleep timer that fades out. Sound plays while Nightwise is open. If your phone pauses it when the screen locks, leave the app in the foreground.
- **Sleep vs need over time:** a 7-night rolling average of your sleep against your need, with any shortfall shaded, plus a trend line showing how regular your bedtime is.
- **Not included:** snoring or sleep-talk detection. That would mean recording with the microphone all night, and Nightwise deliberately has no microphone access and no internet access.
- **First-launch walkthrough:** 3 short screens covering what Nightwise learns, setting alarms up to ring reliably, and bringing in your history.
- **Sleep efficiency:** the share of your time in bed spent asleep. If it stays under 85%, you get simple CBT-I-style habit tips and a suggestion to talk to a doctor if it's been going on for a long time.
- **Automatic backups:** a copy of everything every day, keeping the last 14, which you can restore from the Journal tab. They're kept in the app's private storage, which Android's own phone backup includes if you have it on.
- **Accessibility:** follows your phone's font size, adds screen-reader labels on the rating buttons and spoken announcements for messages, turns off animations if you've asked your phone to reduce motion, and uses higher-contrast secondary text.
- **Weekly report:** this week compared with last week.
- **Home-screen widget:** tonight's bedtime, wake time and sleep debt.
- **Sunrise alarm screen:** the screen glows from night blue to dawn while the alarm sound rises.
- **Sleep Cycle import:**
  - Export from Sleep Cycle: Profile → More → Database → Export Database to CSV.
  - Then either share the file to Nightwise, or use Journal → Import from Sleep Cycle.

## How accurate is it?

The model was tested on simulated people whose real sleep need, body clock and energy timing are known. There were 96 people for each length of history, across six patterns: a lark with a 9-to-5, an in-between type with a 9-to-5, an owl with an early job, an owl with no alarms, an irregular schedule, and someone who rarely rates their mornings. Errors are average misses, in minutes:

| Data logged | Sleep need | Body clock (natural mid-sleep) | Energy-curve timing |
|---|---|---|---|
| 1 week | ±30 min | ±19 min | ±33 min |
| 2 weeks | ±22 min | ±14 min | ±26 min |
| 1 month | ±18 min | ±11 min | ±23 min |
| 2 months | ±18 min | ±11 min | ±25 min |

For comparison, using population averages with no learning misses by about ±33 min (sleep need), ±60 min (body clock) and ±33 min (energy timing).

What testing changed:
- **Body clock:** the estimate now blends the standard Munich calculation with your sleep-onset time on free days. On free days you fall asleep on your body's own schedule even if you then sleep in, so onset gives a second, independent reading. This cut the body-clock error by 27%.
- **Energy curve:** the timing fit is now more cautious, because single energy ratings are noisy. This cut its error by about 18%.

Known weak spot: owls with early alarms are still placed about 25 minutes earlier than they really are. Their few free days are partly recovery sleep, and that blurs the signal. A few alarm-free weekends help.

The test harness is `tools/validate-model.js` (it runs with Playwright). These are simulations, not a clinical validation.

## Getting the APK

The workspace this was written in has no Android SDK, so the project hasn't been compiled yet. Use either of these to build it.

**A. GitHub, no installs needed**

1. Create an empty GitHub repository and upload this folder's contents, or ask Claude to push it once GitHub is connected in claude.ai settings.
2. The included workflow (`.github/workflows/build.yml`) builds the app on every push.
3. Open the repository's **Actions** tab, open the latest run and download **nightwise-apk**.
4. Unzip it and open `app-debug.apk` on your phone. Android will ask you to allow installs from that source.

**B. Android Studio**

1. Open this folder in Android Studio (Koala or newer).
2. Plug in your phone with USB debugging turned on.
3. Press Run.

If a build fails, copy the error log and send it to Claude.

## Permissions and why they're needed

| Permission | Why |
|---|---|
| Notifications | Alarms, bedtime and light reminders, and the "tracking" notice |
| Alarms & reminders (exact alarms) | So the alarm rings on time |
| Foreground service (health) + sensors | Reading the motion sensor overnight while the screen is off |
| Full-screen notifications | Showing the alarm over the lock screen |
| Run at startup | Re-setting reminders after the phone restarts |
| Health Connect: sleep (read/write, past data) | Importing sleep from other apps, and saving tracked nights if you turn that on |

The app has **no internet permission**. Your sleep data stays on the phone. You can save a copy with Journal → Copy backup.

## Project layout

- `web/index.html`: the app's interface and all the sleep modelling. You can also open it in a browser. After changing it, run `./sync-web.sh` to copy it into `app/src/main/assets/`.
- `app/src/main/java/com/nightwise/app/` contains the native parts:
  - `TrackingService`: overnight motion recording and the smart-alarm trigger
  - `AlarmActivity`: the lock-screen alarm
  - `Alarm` / `Bedtime`: scheduling
  - `Bridge`: the functions the interface calls

It's a self-tracking tool, not a medical device.
