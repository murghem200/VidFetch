// Offline, synthetic fixtures. No credentials, network or live accounts.
const fs = require("node:fs");
const vm = require("node:vm");
const assert = require("node:assert/strict");
const script = fs.readFileSync(__dirname + "/../android/assets/story.js", "utf8");
const id = "4000000000000000001";
const other = "4000000000000000002";
const image = "https://scontent.cdninstagram.com/photo.jpg";
const video = "https://video.fbcdn.net/sample.mp4";
const pic = {pk:id, image_versions2:{candidates:[{url:image+"?small",width:100,height:200},
    {url:image,width:1080,height:1920}]}};
const movie = {...pic,id:id+"_99", pk:undefined,video_versions:[{url:video}]};
function element(tagName, src, width=360, height=640) {
    return {tagName,src,closest:()=>null,getBoundingClientRect:()=>({
        top:0,bottom:height,left:0,right:width,width,height
    })};
}
function probe({media, url, origin, login=false, elements=[], fetch}={}) {
    const sandbox = {
        location:{origin:origin || "https://www.instagram.com",pathname:"/stories/demo/"+(url||id)+"/"},
        document:{querySelector:()=>login,querySelectorAll:q=>q.startsWith("script")?
            (media?[{textContent:typeof media==="string"?media:JSON.stringify(media)}]:[]):elements},
        URL,window:{},atob,innerHeight:640,innerWidth:360,getComputedStyle:()=>({}),fetch
    };
    const run=vm.runInNewContext(script,sandbox);
    return (manual=false)=>JSON.parse(JSON.stringify(run(id,manual)));
}
async function test() {
    assert.deepEqual(probe({media:[{...pic,pk:other},pic]})(),["IMG",image,""]);
    assert.deepEqual(probe({media:movie})(),["VIDEO",video,image]);
    assert.deepEqual(probe({media:JSON.stringify(pic).replace('"'+id+'"',id)})(),["IMG",image,""]);
    assert.equal(probe({media:JSON.stringify({...pic,pk:other}).replace('"'+other+'"',other)})(),"waiting");
    assert.equal(probe({media:{...pic,is_video:true}})(),"waiting");
    assert.equal(probe({media:{...pic,media_type:2},elements:[element("IMG",image)]})(true),"waiting");
    assert.equal(probe({media:pic,url:other})(),"moved");
    assert.equal(probe({media:pic,origin:"https://www.instagram.com.example.org"})(),"moved");
    assert.equal(probe({media:pic,login:true})(),"login");
    assert.equal(probe({elements:[element("IMG",image,60,60)]})(true),"waiting");
    assert.equal(probe({elements:[element("IMG",image),element("VIDEO","blob:test")]})(true),"waiting");
    assert.equal(probe({elements:[element("IMG","https://other.example.org/file")]})(true),"waiting");
    const visible=probe({elements:[element("VIDEO",video)]});
    assert.equal(visible(),"waiting");
    assert.deepEqual(visible(true),["VIDEO",video,""]);
    const cache=n=>image+"?ig_cache_key="+btoa(n);
    assert.equal(probe({elements:[element("IMG",cache(other))]})(true),"waiting");
    assert.deepEqual(probe({elements:[element("IMG",cache(id))]})(),["IMG",cache(id),""]);
    let calls=0;
    const session=probe({fetch:async (url,opts)=>{
        assert.equal(url,"/api/v1/media/"+id+"/info/");
        assert.equal(opts.credentials,"same-origin");
        assert.equal(opts.redirect,"error");
        calls++;
        return {ok:true,headers:{get:()=>"application/json"},text:async()=>JSON.stringify({items:[movie]})};
    }});
    assert.equal(session(),"waiting");
    await new Promise(resolve=>setImmediate(resolve));
    assert.deepEqual(session(),["VIDEO",video,image]);
    assert.equal(calls,1);
    console.log("PASS: story metadata, exact IDs, route, login, media validation, viewer selection and same-origin response");
}
test().catch(e=>{console.error(e);process.exitCode=1;});
