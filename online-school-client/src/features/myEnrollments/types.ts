import type { SaveFailure } from '@/features/courseForm/types'

export type CancelOutcome = { ok: true; courseTitle: string } | { ok: false; failure: SaveFailure }
