export const powerLabel=car=>({fuel:'Xăng / Dầu',electric:'Điện',hybrid:'Điện – Xăng'}[car.powerType||'fuel']||'Xăng / Dầu');
export function currentOdo(state,car){return Math.max(Number(car.odo)||0,...state.transactions.filter(t=>t.carId===car.id).map(t=>Number(t.odo)||0),...(state.handovers||[]).filter(h=>h.carId===car.id).map(h=>Number(h.odo)||0));}
export function overviewSummary(state,today){const month=today.slice(0,7),list=state.transactions.filter(t=>t.date.startsWith(month)),cost=items=>items.reduce((s,t)=>s+Number(t.amount||0),0),fuel=list.filter(t=>t.category==='fuel'),charge=list.filter(t=>t.category==='charge'),rental=list.filter(t=>t.category==='battery_rental'),maintenance=list.filter(t=>['maintenance','major_maintenance'].includes(t.category));const [year,m]=month.split('-').map(Number),months=[];for(let offset=5;offset>=0;offset--){const d=new Date(Date.UTC(year,m-1-offset,1)),key=d.toISOString().slice(0,7);months.push({month:key,total:cost(state.transactions.filter(t=>t.date.startsWith(key)))});}return {month,total:cost(list),energy:cost([...fuel,...charge,...rental]),liters:fuel.reduce((s,t)=>s+Number(t.liters||0),0),chargeCount:charge.length,rentalCount:rental.length,maintenance:cost(maintenance),maintenanceCount:maintenance.length,months,cars:state.cars.slice().sort((a,b)=>a.plate.localeCompare(b.plate,'vi',{numeric:true})).map(car=>({...car,odo:currentOdo(state,car),cost:cost(list.filter(t=>t.carId===car.id))}))};}
// The total paid is authoritative; editing liters derives unit price rather than changing the total.
// Xăng dầu: Đơn giá × Số lít = Thành tiền. Hai ô người dùng nhập gần nhất (có giá trị > 0) là đúng,
// ô thứ ba được tính lại; không bao giờ xóa ô người dùng đã nhập.
export const FUEL_FIELDS=['amount','price','liters'];
export function rememberFuelEdit(recent,source){return [source,...(recent||[]).filter(s=>s!==source)].slice(0,2);}
export function initialFuelEdits(values){return FUEL_FIELDS.filter(f=>Number(values?.[f])>0).slice(0,2);}
export function solveFuel(values,recent){
  const v={amount:Number(values?.amount)||0,price:Number(values?.price)||0,liters:Number(values?.liters)||0},[a,b]=recent||[];
  if(!a||!b||!(v[a]>0)||!(v[b]>0))return {};
  const target=FUEL_FIELDS.find(f=>f!==a&&f!==b);
  if(target==='amount')return {amount:Math.round(v.price*v.liters)};
  if(target==='price')return {fuelPrice:Math.round(v.amount/v.liters*100)/100};
  return {liters:Math.round(v.amount/v.price*1000)/1000};
}
export function calculateFuel(amount,price,liters,source,basis='price'){amount=Number(amount);price=Number(price);liters=Number(liters);const byLiters=source==='liters'||source==='amount'&&basis==='liters';if(byLiters)return {fuelPrice:amount>0&&liters>0?Math.round(amount/liters*100)/100:''};return {liters:amount>0&&price>0?Math.round(amount/price*1000)/1000:''};}
