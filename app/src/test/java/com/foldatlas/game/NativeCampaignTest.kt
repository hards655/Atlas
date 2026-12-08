package com.foldatlas.game

import org.junit.Test
import org.junit.Assert.*
import java.io.File

class NativeCampaignTest {
    @Test fun allThousandLevels() {
        val levels=ReferenceCampaign.read(File("build/generated/nativeAssets/reference-campaign.tsv").readText())
        assertEquals(1000,levels.map{it.rows.joinToString("\n")}.toSet().size)
        val counts=IntArray(5);val fails=mutableListOf<String>();var won=0
        for((i,d) in levels.withIndex()){
            val e=Engine(d);var actions=0;val trace=ArrayDeque<String>()
            while(!e.won&&!e.lost&&actions<350){
                val route=e.requestHint()?:break
                val move=route.moves.first()
                move.mirror?.let{p->var turns=0;while(e.mirrors[p]!=move.angle&&turns++<4)e.rotate(p)}
                e.tap(move.aim);actions++;trace.addLast("move="+move.from+"->"+move.aim+" time="+e.time+" wait="+e.waitingForSafe+" timed="+move.timed);if(trace.size>6)trace.removeFirst()
                var frames=0
                do{e.step(1.0/120);frames++}while(e.moving&&!e.won&&!e.lost&&frames<2600)
                if(e.lives<3)break
            }
            if(e.won&&e.lives==3){won++;counts[i/200]+=actions}else fails.add("level="+d.number+" family="+d.family+" actions="+actions+" lives="+e.lives+" pos="+e.cell+" targets="+e.targets.size+" damage="+e.lastDamage+" at="+e.damageAt+" trace="+trace+" map="+d.rows.joinToString("\n"))
            if((i+1)%100==0)println("Native "+(i+1)+" / 1000; won="+won+" failures="+fails.size)
        }
        val report="Won: "+won+"/1000\nUnique: 1000\nAverage actions by 200: "+counts.joinToString{(it/200.0).toString()}+"\n"+fails.joinToString("\n\n")
        File("build/native-campaign-report.txt").apply{parentFile.mkdirs();writeText(report)}
        println(report)
        assertTrue(fails.take(5).joinToString("\n"),fails.isEmpty())
        assertTrue("Difficulty must grow in every 200-level band: "+counts.joinToString(),counts.toList().zipWithNext().all{it.second>it.first})
    }
}
