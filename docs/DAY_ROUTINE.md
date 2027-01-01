# Daily routine (1.16)

Your own day — wake up, gym, work, breaks, study, bed — on a schedule for weekdays, another for
weekends (or any days you choose), independent of any calendar. Each step is ticked off on the
day, and the history is shown as a GitHub-style contribution grid with streaks. Full version first
(flag `DAILY_ROUTINE`).

Open it from the home screen's menu (long-press ▸ Daily routine), the button in To-dos & planner,
the home widget, the Feature Hub, or search "routine".

## Schedules

- A schedule has a name, the days it is for, and its steps. Each day of the week belongs to at
  most one schedule, so "Weekdays" (Mon–Fri) and "Weekends" (Sat, Sun) cover the week, but a
  "Friday" schedule works too.
- A step has a name, a kind (wake up, exercise, work, break, study, meal, home, free time, bed,
  other), a start time and how long it lasts (or "just a moment": it then lasts until the next
  step).
- Up to 7 schedules and 30 steps each. Start from the weekday and weekend examples and change
  them, or make your own.
- **Remind me when each step starts** (off unless you turn it on, per schedule): a notification
  with a **Done** button. Only one alarm is set at a time, for the next step; none at all when no
  schedule has reminders on.

## Today

The schedule for today, its steps in time order, and where each stands: done, **now** (started and
not over), **next**, later, or "not ticked off" (over and not done). Tap a step or its box to tick
it off; tap again to undo. The header shows how much is done and your current streak.

## History

- **Contribution grid:** the last 26 weeks, one square per day (rows Monday to Sunday, a column
  per week). Empty outline: no routine that day; grey: nothing ticked; then lighter to darker for
  up to half, three quarters, nearly all, and everything done. Tap a day to see what was done.
- **Streaks:** days in a row with everything done. A day without a routine doesn't break a streak,
  and today doesn't break it while it is still going.
- **Last 30 days:** steps done out of steps scheduled, and the number of perfect days.
- Days you didn't open the routine are filled in (as nothing ticked) the next time you do, back to
  when your first schedule was made.
- Each day keeps its own total: changing a schedule later doesn't rewrite the past.
- **Clear the history** (or Settings ▸ Privacy & data) deletes the ticks and the grid; schedules
  stay.

## Holidays (1.38)

Full version first (flag `ROUTINE_HOLIDAYS`). On a holiday no schedule applies: there is nothing
to tick off, no reminder rings, and the day doesn't break a streak (it is recorded like a day with
no routine).

- **Holidays tab:** **Add a holiday** asks for an optional name (up to 40 characters, e.g. Diwali)
  and the days: one day or a range picked in the calendar, or Today / Tomorrow. Upcoming holidays
  are listed soonest first with how far off they are ("tomorrow", "in 21 days", "now, until Sat 5
  Dec"); past ones are under **Past holidays**. Tap one to change or delete it.
- Up to 100 holidays, each up to 90 days. Holidays may overlap, but one that is entirely inside
  another is refused ("already a holiday"); on a day in two, the shorter one's name is shown.
- **Today tab:** on a holiday, "Holiday today: *name*" with **It's not a holiday** (which takes
  today out: a longer holiday is shortened or split). Otherwise a holiday in the coming week is
  mentioned under the progress, and **Mark today as a holiday** is below the steps.
- **History:** holiday squares have their own colour (see the legend); tapping one says
  "Holiday: *name*". Adding or removing a holiday re-records the days it covers up to today, so
  the grid and streaks follow; what was ticked is kept.
- **Home widget:** "Holiday today: *name*. Nothing in your routine."
- **Assistant** (with `ROUTINE_ASSISTANT`): "tomorrow is a holiday", "mark Friday as a holiday",
  "add a holiday on 26 January for Republic Day", "I'm on leave from 24 to 28 December", "Diwali
  holiday on 8 Nov", "holidays next week", "take Monday off", "remove the holiday on Friday",
  "tomorrow isn't a holiday", "remove the Diwali holiday", "show my holidays". Dates without a year
  mean the next one; "12/1" is 12 January (day first). Adding and removing need a Confirm tap and
  have Undo; removing days inside a holiday shortens or splits it. The model has three more
  `manage_routine` actions (`add_holiday`, `remove_holiday`, `show_holidays`) with a `date`
  argument (`YYYY-MM-DD` or `YYYY-MM-DD to YYYY-MM-DD`); the days the user said win over the
  model's.

## Home widget

Long-press the home screen ▸ Widgets ▸ AI Launcher ▸ **Daily routine**. Since 1.17 it is a
simple timeline: the day and the schedule with how much is done, then from the step happening now,
a coloured badge per step joined by a line, its time span and name, and a round tick in the step's
colour. At one row high it shows just the current (or next) step. Long-press it ▸ the palette
button to make it square, glass, any colour or see-through (WIDGET_STYLES).

## Data and privacy

Everything stays on the phone, in the app's database (version 10: `day_schedules`, `day_steps`,
`day_checks`, `day_records`; version 11 adds `day_holidays`), out of Android's cloud backup.
Schedules, history and holidays are part of a user profile's **To-dos, planner and reminders**
category (`day_routine`, `day_routine_history`, `day_routine_holidays`; see
[PROFILE_FORMAT.md](PROFILE_FORMAT.md)). No new permission: reminders use the notification and
alarm permissions AI Launcher already has.

Code: `domain/dayroutine/` (models and rules), `data/dayroutine/` (repository, reminders),
`presentation/dayroutine/` (screen), `presentation/home/DayRoutineWidget.kt`.
