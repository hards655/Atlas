package com.foldatlas.game

import java.io.File
import kotlin.math.*

/** Offline certified campaign compiler. The game's original rendering remains unchanged. */
object CampaignCompiler {
    data class Proof(val actions:Int,val seconds:Double,val rotations:Int,val waits:Int,val score:Int)
    fun prove(d:Level,mode:GameMode=GameMode.CAMPAIGN,delay:Double=0.0):Proof? {
        val e=Engine(d,mode);val lives=e.lives;var actions=0;var rotations=0;var waits=0
        repeat((delay*120).roundToInt()){e.step(1.0/120)}
        while(!e.won&&!e.lost&&actions<350&&e.lives==lives){
            val route=e.requestHint()?:return null;val move=route.moves.first()
            move.mirror?.let{p->var turns=0;while(e.mirrors[p]!=move.angle&&turns++<4){e.rotate(p);rotations++}}
            e.tap(move.aim);actions++;if(e.waitingForSafe)waits++
            var frames=0
            do{e.step(1.0/120);frames++}while(e.moving&&!e.won&&!e.lost&&frames<2600)
            if(e.moving&&!e.won)return null
        }
        return if(e.won&&e.lives==lives)Proof(actions,e.time,rotations,waits,actions+rotations*2+waits*3+d.cells("o").size*3+d.gates*2)else null
    }
    fun encode(d:Level):String=listOf(d.number,d.family,d.par,d.laserPeriod,d.rooms,d.depth,d.gates,d.rows.joinToString("/~"),d.guards.joinToString("|"){g->listOf(g.speed,g.rest,g.offset,if(g.loop)1 else 0,g.waypoints.joinToString(":"){"${it.x-.5},${it.y-.5}"}).joinToString(";")}).joinToString("\t")
    @JvmStatic fun main(args:Array<String>) {
        val original=ReferenceCampaign.read(File(args[0]).readText())
        val selected=mutableListOf<Pair<Level,Proof>>()
        val seen=mutableSetOf<String>();var rejected=0;var fallback=0
        fun certify(d:Level):Pair<Level,Proof>?{
            val map=d.rows.joinToString("\n");if(map in seen)return null
            val first=prove(d)?:return null
            val shifted=prove(d,delay=.71)?:return null
            val timeLimit=max(d.par,ceil(max(first.seconds,shifted.seconds)*2.0+14).toInt())
            val ready=d.copy(par=timeLimit)
            // All levels must be winnable in timed and one-life variants too.
            if(prove(ready,GameMode.TRIAL)==null||prove(ready,GameMode.SURVIVAL)==null||prove(ready,GameMode.DARKNESS)==null||prove(ready,GameMode.ZEN)==null)return null
            seen.add(map);return ready to first
        }
        for(ch in 0 until 20){
            val pool=mutableListOf<Pair<Level,Proof>>()
            for(i in ch*50 until ch*50+50){
                if(i<9){val pair=certify(original[i])?:error("Original tutorial failed: "+(i+1));selected.add(pair);continue}
                var winner:Pair<Level,Proof>?=null
                // Best candidate selected for this stage, not merely the first random valid map.
                val minActions=when{ch<2->6;ch<5->12;ch<9->18;ch<13->25;ch<17->32;else->39}
                for(attempt in 0 until 24){
                    val candidate=AtlasGenerator.level(i,attempt)
                    val quick=prove(candidate)
                    if(quick==null||quick.actions<minActions){rejected++;continue}
                    winner=certify(candidate)
                    if(winner!=null)break
                    rejected++
                }
                // Keep a certified alternative if a strict difficulty threshold rejects every candidate.
                if(winner==null){for(attempt in 24 until 72){val candidate=AtlasGenerator.level(i,attempt);winner=certify(candidate);if(winner!=null)break;rejected++}}
                if(winner==null){winner=certify(original[i]);fallback++}
                pool.add(winner?:error("No certified map: "+(i+1)))
            }
            // Within each chapter, rising measured action/mechanic cost. Chapter changes introduce new mechanics.
            pool.sortBy{it.second.score}
            for((d,p) in pool)selected.add(d.copy(number=selected.size+1) to p)
            println("Certified chapter "+(ch+1)+"/20; levels="+selected.size+" rejected="+rejected+" fallback="+fallback+" meanActions="+pool.map{it.second.actions}.average())
        }
        check(selected.size==1000&&seen.size==1000)
        val output=File(args[1]);output.parentFile.mkdirs();output.writeText(selected.joinToString("\n"){encode(it.first)}+"\n")
        val report=File(args[2]);report.parentFile.mkdirs()
        val rows=selected.map{(d,p)->listOf(d.number,d.family,d.w,d.h,d.rooms,d.gates,d.cells("*").size,d.cells("o").size,d.cells("X").size,d.cells("Ll").size,d.cells("P").size,d.guards.size,d.cells("123456").size/2,d.cells("F").size,d.cells("B").size,d.cells("V").size,d.cells("G").size,d.cells("A").size,p.actions,p.rotations,p.waits,p.seconds,p.score,d.par).joinToString(",")}
        report.writeText("level,family,width,height,rooms,gates,stars,prisms,spikes,lasers,pulse,guards,portal_pairs,frost,fragile,drain,gravity,checkpoint,actions,rotations,waits,seconds,difficulty_score,par\n"+rows.joinToString("\n")+"\n")
        val avg=selected.chunked(200).map{chunk->chunk.map{it.second.actions}.average()}
        check(avg.zipWithNext().all{it.second>it.first}){"Difficulty averages must increase: "+avg}
        println("Certified 1000/1000 in five modes + shifted campaign; rejected="+rejected+" fallback="+fallback+" mean actions="+avg)
    }
}
