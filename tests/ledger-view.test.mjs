import {test} from 'node:test';import assert from 'node:assert/strict';import {calculateFuel,solveFuel,rememberFuelEdit,initialFuelEdits,overviewSummary,currentOdo} from '../web/ledger-view.mjs';
test('fuel preserves total paid and derives volume or price from the most recent manual basis',()=>{assert.deepEqual(calculateFuel(250000,25000,0,'price'),{liters:10});assert.deepEqual(calculateFuel(250000,25000,8,'liters'),{fuelPrice:31250});assert.deepEqual(calculateFuel(300000,31250,8,'amount','liters'),{fuelPrice:37500});assert.deepEqual(calculateFuel(300000,20000,8,'amount','price'),{liters:15});assert.deepEqual(calculateFuel(100000,23000,0,'price'),{liters:4.348});assert.deepEqual(calculateFuel(250000,0,0,'price'),{liters:''});assert.deepEqual(calculateFuel(250000,25000,0,'liters'),{fuelPrice:''});assert.deepEqual(calculateFuel(0,25000,10,'amount'),{liters:''});});
test('overview rolls six calendar months across year boundary and retains only supplied visibility',()=>{const state={cars:[{id:'a',plate:'A',odo:2000,powerType:'fuel'}],transactions:[{carId:'a',date:'2026-01-01',category:'fuel',amount:100,liters:4,odo:2200},{carId:'a',date:'2026-01-03',category:'maintenance',amount:200,odo:2100},{carId:'a',date:'2025-12-02',category:'charge',amount:300,odo:1900}]};const s=overviewSummary(state,'2026-01-05');assert.deepEqual(s.months.map(x=>x.month),['2025-08','2025-09','2025-10','2025-11','2025-12','2026-01']);assert.equal(s.total,300);assert.equal(s.energy,100);assert.equal(s.liters,4);assert.equal(s.maintenance,200);assert.equal(s.cars[0].cost,300);assert.equal(s.cars[0].odo,2200);assert.equal(s.months[4].total,300);assert.equal(currentOdo(state,{id:'b',odo:500}),500);});
test('fuel: any two of price, litres and amount compute the third without clearing what was typed',()=>{
  let recent=rememberFuelEdit([],'price');
  assert.deepEqual(solveFuel({price:23500,liters:0,amount:0},recent),{},'one field typed: nothing changes, nothing cleared');
  recent=rememberFuelEdit(recent,'liters');
  assert.deepEqual(solveFuel({price:23500,liters:40,amount:0},recent),{amount:940000},'price then litres gives amount');
  recent=rememberFuelEdit(recent,'amount');
  assert.deepEqual(recent,['amount','liters']);
  assert.deepEqual(solveFuel({price:23500,liters:40,amount:1000000},recent),{fuelPrice:25000},'amount then litres gives price');
  assert.deepEqual(solveFuel({price:25000,liters:0,amount:500000},['amount','price']),{liters:20},'amount and price give litres');
  assert.deepEqual(solveFuel({price:23000,liters:0,amount:100000},['price','amount']),{liters:4.348});
  assert.deepEqual(solveFuel({price:0,liters:40,amount:0},['price','liters']),{},'a zero field never triggers a calculation');
  assert.deepEqual(initialFuelEdits({amount:500000,price:25000,liters:20}),['amount','price']);
  assert.deepEqual(initialFuelEdits({amount:0,price:25000,liters:20}),['price','liters']);
});
