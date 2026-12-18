// Inspect numeric tensor types and stored weight bytes in the bundled TFLite FlatBuffer.
// Run node tests/ModelStats.cjs from the project root. TFLite schema v2.16.1.
const b=require('fs').readFileSync('assets/voice/yamnet.tflite')
if(b.toString('ascii',4,8)!=='TFL3')throw Error('not a Lite model')
const int=p=>b.readInt32LE(p), short=p=>b.readUInt16LE(p),ref=p=>p+int(p)
function field(x,k){
  const v=x-int(x),p=v+4+2*k
  return p<v+short(v)&&short(p)?x+short(p):0
}
function vec(x,k){
  const p=ref(field(x,k))
  return Array.from({length:int(p)},(_,i)=>ref(p+4+4*i))
}
const model=ref(0),buffers=vec(model,4),types={0:'FLOAT32',2:'INT32',8:'COMPLEX64',9:'INT8'}
const seen=new Set(),summary={}
for(const graph of vec(model,2))for(const t of vec(graph,0)){
  const f=field(t,1),ty=types[f?b[f]:0],id=field(t,2)?int(field(t,2)):0
  const o=summary[ty]??={tensors:0,constantBytes:0}
  o.tensors++
  if(id&&!seen.has(id)){
    const d=field(buffers[id],0)
    if(d)o.constantBytes+=int(ref(d))
    seen.add(id)
  }
}
console.log({fileBytes:b.length,summary})
