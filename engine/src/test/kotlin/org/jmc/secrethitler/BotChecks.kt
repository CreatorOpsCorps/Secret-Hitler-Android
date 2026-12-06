package org.jmc.secrethitler
import kotlin.random.Random

fun main() {
    var assertions=0; var steps=0; val outcomes=mutableMapOf<String,Int>(); val humanRoles=mutableSetOf<Role>(); val phases=mutableSetOf<Phase>(); var mixed=0; var solo=0; var botsOnly=0
    fun verify(value:Boolean) { check(value); assertions++ }
    for(n in 5..10) for(d in Difficulty.entries) for(seed in 0 until 40) {
        val humans=when(seed%3){0->0;1->1;else->2}; when(humans){0->botsOnly++;1->solo++;else->mixed++}
        val game=Game(List(n){"Seat $it"},Random(seed*31+n*7919+d.ordinal))
        val all=List(n){id->Bot(id,Personality.entries[id%Personality.entries.size],d,Random(seed*379+id*23+n))}
        val table=BotTable(all.drop(humans).associateBy{it.id}); var turn=0
        while(game.publicState().phase!=Phase.FINISHED) {
            check(++turn<5000); steps++; val s=game.publicState(); phases.add(s.phase); val id=s.nextActor!!
            verify(game.conserved()); verify(runCatching{game.privateView((id+1)%n)}.isFailure)
            val messages=table.discussion(s); verify(s.phase==Phase.NOMINATE || messages.isEmpty())
            if(s.phase==Phase.ROLES && id<humans) humanRoles.add(game.privateView(id).role!!)
            val before=game.publicState()
            if(!table.step(game)) {
                verify(id<humans && game.publicState()==before)
                val humanHarness=BotTable(mapOf(id to all[id])); verify(humanHarness.step(game))
            }
            val after=game.publicState()
            if(s.phase==Phase.VOTE && after.phase==Phase.VOTE) verify(after.observations==s.observations && after.votes==s.votes)
            if(s.phase!=Phase.FINISHED && after.phase!=Phase.FINISHED) verify(runCatching{game.revealFinalRoles()}.isFailure)
        }
        verify(game.conserved()); val result=game.publicState().reason!!; outcomes[result]=(outcomes[result]?:0)+1
    }
    verify(outcomes.size==4); verify(humanRoles.size==3); verify(phases.containsAll(Phase.entries.filter{it!=Phase.FINISHED}))
    // A known fascist ally must elect Hitler at the winning threshold on Hard.
    val seats=List(5){Seat(it,"S$it",true)}
    val bot=Bot(0,Personality.ANALYST,Difficulty.HARD,Random(1))
    val base=PublicState(seats,0,null,0,3,0,Phase.ROLES,null,emptyMap(),null,null,0,emptyList(),false,14,0,emptyList())
    verify(bot.decide(base,PrivateView(Role.FASCIST,mapOf(1 to Role.HITLER)))==BotMove.Acknowledge)
    verify(bot.decide(base.copy(phase=Phase.VOTE,nominee=1),PrivateView())==BotMove.Vote(true))
    println("PASS: ${botsOnly+solo+mixed} matches (all-bot=$botsOnly, solo-seat harness=$solo, mixed-seat harness=$mixed); $steps actions; $assertions assertions; outcomes=$outcomes; human roles=$humanRoles; phases=$phases")
}
