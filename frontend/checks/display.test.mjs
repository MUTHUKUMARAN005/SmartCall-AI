import test from 'node:test'
import assert from 'node:assert/strict'
import {local,when,money,toInstant} from '../src/api.ts'

test('India wall time round trips without using local offset',()=>{
  const iso='2026-12-22T05:30:00Z'
  assert.equal(local(iso),'2026-12-22T11:00')
  assert.equal(Date.parse(toInstant(local(iso))),Date.parse(iso))
  assert.match(when(iso),/11:00/)
})

test('empty schedule and INR grouping',()=>{
  assert.equal(toInstant(''),null)
  assert.equal(when(null),'None')
  assert.equal(money.format(350000),'₹3,50,000')
})
