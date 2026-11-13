# B-19's check: is a named voice found again, and is nobody else given its name

[B-19](../../../backlog/B-19-voice-profiles.md) sets two thresholds for naming a voice by a profile.
**Not RQ4's verdict** — RQ4's "an enrolled voice recognised in at least 9 of 10 later meetings" is the
owner's meetings (B-06). This is a proxy, chosen because the cache holds one meeting per AMI series:
each speaker's first half of a meeting stands for the meeting they were named in, the second half for
the next meeting.

## Method

`Halves.java` here, on the pipeline's classes and the B-34 cache: for each speaker of `ES2004a` and
`TS3003a`, the reference's turns split at the meeting's middle; from each half up to 20 s of the
longest turns — how the pipeline embeds a voice — through `WeSpeakerDiarizer.embed`, normalized. Each
second-half voice is compared by cosine with all eight first-half "profiles".

```
java -cp <pipeline's runtime classpath> docs/research/rq4/b19/Halves.java
```

## Results, 2026-11-13 (`runs/2026-11-13/halves.tsv`)

| Later voice | Nearest profile | Its cosine | Own profile's | Highest other |
|---|---|---|---|---|
| ES2004a FEE013 | itself | 0.923 | 0.923 | 0.331 |
| ES2004a FEE016 | itself | 0.770 | 0.770 | 0.319 |
| ES2004a MEE014 | itself | 0.671 | 0.671 | 0.345 |
| ES2004a MEO015 | itself | 0.856 | 0.856 | 0.385 |
| TS3003a MTD0010ID | **MTD009PM** | 0.503 | 0.374 | 0.503 |
| TS3003a MTD009PM | itself | 0.893 | 0.893 | 0.531 |
| TS3003a MTD011UID | itself | 0.630 | 0.630 | 0.505 |
| TS3003a MTD012ME | itself | 0.799 | 0.799 | 0.303 |

**How to read it.**

- **A speaker's own halves meet at 0.63–0.92; different speakers at most at 0.53** — except MTD0010ID,
  who speaks little in TS3003a and whose halves meet at 0.37, below another speaker.
- **The thresholds B-19 takes: at least 0.6, and at least 0.1 above the next profile.** On these eight
  they name seven right and none wrong; MTD0010ID's nearest, 0.503, is below 0.6 and stays unnamed —
  the failure the product prefers, since a wrong name is worse than none.
- **Seven of eight is under RQ4's nine of ten**, on a proxy that is harder in one way (half a meeting
  of speech) and easier in another (the same room and microphones). The owner's meetings decide (B-06).
