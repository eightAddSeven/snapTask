# Chart verification receipt

verify-charts: 08_schedule.svg | object=schedule-reflow | type=gantt | mode=decomposable-calc | scale=09-18 (from ticks, 3-hour intervals) | calc=manual repeated interval check | svg=unchanged

The left and right timelines each span 430 px from 09 to 18, so one hour equals 47.78 px. Before insertion, course report spans 09-12 (143 px), lab spans 13-15 (96 px), and review spans 16-18 (96 px). After insertion, application spans 09-10 (48 px), report spans 10-12 (96 px), lab remains 13-15 (96 px), and review remains 16-18 (96 px). All drawn starts and widths match the declared scenario intervals within rounding tolerance.
