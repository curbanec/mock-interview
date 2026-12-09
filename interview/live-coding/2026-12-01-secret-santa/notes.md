synchronized is still standard, idiomatic Java in 21 and later, and using it in an interview won't count against you. Interviewers judge whether you can say what's shared, how small the locked section is, and what the lock costs. The keyword itself isn't the issue.

The one Java 21 caveat. With virtual threads on Java 21 to 23, a virtual thread that blocks inside synchronized (on I/O, a sleep, a slow call) pins its carrier thread. Back then, the advice was to use ReentrantLock for locks held while blocking. Java 24 removed that limitation. Your matcher does no
I/O while holding the lock, so it wouldn't apply to you on 21 either. It's still worth mentioning to show you know it.
How strong candidates use locks:
- Prefer atomic operations when one exists. For a single map entry, ConcurrentHashMap.compute, computeIfAbsent and putIfAbsent give you atomicity without writing a lock yourself.
- Use a lock when several steps must happen together. Your check-then-record across a whole draw is exactly that case, and synchronized fits it.
- Keep locks narrow: per family, not global, and never around I/O.
- Reach for ReentrantLock when you need something synchronized can't do: a timeout with tryLock, an interruptible wait, or a fairness policy.
- Prefer immutability. Data that's never modified after creation needs no lock.

The senior-level point. Any in-memory lock only works inside one process. If the service runs on two servers, two requests can still draw the same family's year at once. The real answer then is a database unique constraint on (family, year), or optimistic locking. Saying "in memory I'd lock per
family; across instances I'd use a unique constraint on family and year" in an interview covers both levels in one sentence.