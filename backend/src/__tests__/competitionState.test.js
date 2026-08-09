'use strict';

const { computeCompetitionState } = require('../lib/competitionState');

function d(isoDateOnly) {
  return new Date(`${isoDateOnly}T00:00:00.000Z`);
}

describe('computeCompetitionState (single source of truth)', () => {
  const base = {
    adminState: 'active',
    startDate: d('2026-01-01'),
    endDate: d('2026-01-10'),
    allowLateSubmissions: false,
    lateGraceDays: 0,
  };

  test('draft admin_state always wins, regardless of dates', () => {
    const c = { ...base, adminState: 'draft' };
    expect(computeCompetitionState(c, d('2026-01-05'))).toBe('draft');
  });

  test('archived admin_state always wins, regardless of dates', () => {
    const c = { ...base, adminState: 'archived' };
    expect(computeCompetitionState(c, d('2026-01-05'))).toBe('archived');
  });

  test('before start_date is upcoming', () => {
    expect(computeCompetitionState(base, d('2025-12-31'))).toBe('upcoming');
  });

  test('within [start_date, end_date] is live', () => {
    expect(computeCompetitionState(base, d('2026-01-01'))).toBe('live');
    expect(computeCompetitionState(base, d('2026-01-10'))).toBe('live');
  });

  test('after end_date with no late submissions allowed is ended', () => {
    expect(computeCompetitionState(base, d('2026-01-11'))).toBe('ended');
  });

  test('after end_date but within grace window is still live when allow_late_submissions is set', () => {
    const c = { ...base, allowLateSubmissions: true, lateGraceDays: 3 };
    expect(computeCompetitionState(c, d('2026-01-11'))).toBe('live');
    expect(computeCompetitionState(c, d('2026-01-13'))).toBe('live');
    expect(computeCompetitionState(c, d('2026-01-14'))).toBe('ended');
  });

  test('late_grace_days is ignored when allow_late_submissions is false', () => {
    const c = { ...base, allowLateSubmissions: false, lateGraceDays: 30 };
    expect(computeCompetitionState(c, d('2026-01-11'))).toBe('ended');
  });
});
