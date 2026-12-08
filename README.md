# Exam Scheduler

SE 302 term project – a desktop application for the Student Affairs office that builds the
exam schedule of an exam interval from the classroom list and the attendance lists.

Team: Serkan, Pelin, Sude, Zeynep, Duru.

Status: in development.

## Goal

Student Affairs gives the program the classrooms with their capacities and the attendance
list of every course. The program places every exam into a day and a time slot so that

- no student has two exams at the same time,
- no student has exams in two consecutive slots,
- no student has more than 2 exams a day,
- a classroom hosts one exam per slot and never exceeds its capacity.

The schedule can then be viewed by day, by course, by classroom and by student, and exported.

## Requirements

- JDK 17 or newer
- Maven 3.8 or newer (downloads JavaFX 21 and JUnit 5 on the first build)

## Build and test

```bash
mvn test
```

## Sample data

`sample-data/` holds the four files given with the project description: classrooms and
capacities, courses, students and attendance lists.

## Planned structure

```
src/main/java/se302/examscheduler/
  model/        classrooms, courses, schedule, settings
  io/           CSV import and export
  scheduler/    the scheduling engine (no UI code)
  validation/   independent check of a finished schedule
  ui/           JavaFX screens
src/test/java/  unit tests
```

## How we work

Every task gets its own branch and a pull request to `main`; a pull request is merged after
a teammate has reviewed it.
