package org.jmc.secrethitler
import kotlin.random.Random

fun main() {
    var checks=0
    fun verify(ok:Boolean, message:String) { check(ok){message}; checks++ }
    val expectedFascists=listOf(1,1,2,2,3,3)
    for(n in 5..10) verify(Game.fascists(n)==expectedFascists[n-5],"official distribution")
    val boards=listOf(listOf(null,null,Power.PEEK,Power.EXECUTE,Power.EXECUTE,null),listOf(null,Power.INVESTIGATE,Power.SPECIAL_ELECTION,Power.EXECUTE,Power.EXECUTE,null),listOf(Power.INVESTIGATE,Power.INVESTIGATE,Power.SPECIAL_ELECTION,Power.EXECUTE,Power.EXECUTE,null))
    for(n in 5..10) for(c in 1..6) verify(Game.powerFor(n,c)==boards[(n-5)/2][c-1],"official board")
    val endings=mutableSetOf<String>(); val powers=mutableSetOf<Power>(); var acceptedVeto=0; var rejectedVeto=0; var chaos=0
    for(n in 5..10) for(seed in 0 until 250) {
        val rng=Random(seed*31+n); val g=Game(List(n){"Seat $it"},rng)
        val roles=mutableMapOf<Int,Role>()
        repeat(n) { id -> val v=g.privateView(id); roles[id]=v.role!!; verify(v.allies.size==when(v.role){Role.LIBERAL->0;Role.HITLER->if(n<=6)1 else 0;Role.FASCIST->Game.fascists(n);null->error("no role")},"role knowledge"); verify(runCatching{g.privateView((id+1)%n)}.isFailure,"private actor isolation"); g.acknowledgeRole(id) }
        verify(runCatching{g.revealFinalRoles()}.isFailure,"no early reveal"); verify(roles.values.count{it==Role.HITLER}==1,"Hitler count"); verify(roles.values.count{it==Role.FASCIST}==Game.fascists(n),"Fascist count")
        var steps=0
        while(g.publicState().phase!=Phase.FINISHED) {
            check(++steps<5000){"game did not terminate"}; val s=g.publicState(); val id=s.nextActor!!
            verify(g.conserved(),"card conservation"); verify(s.tracker in 0..2,"tracker bounds")
            verify(runCatching{g.vote((id+1)%n,true)}.isFailure,"reject wrong phase or actor")
            when(s.phase) {
                Phase.NOMINATE -> { verify(s.eligible.none{it==id || !s.seats[it].alive},"eligibility"); g.nominate(id,s.eligible.random(rng)) }
                Phase.VOTE -> { val prior=s.votes; val oldEvents=s.events; g.vote(id,rng.nextInt(100)<68); val after=g.publicState(); if(after.phase==Phase.VOTE) verify(after.votes==prior && after.events==oldEvents,"no partial ballot leakage"); if(s.tracker==2 && after.tracker==0 && (after.liberal+after.fascist>s.liberal+s.fascist)) {chaos++; verify(after.power==null,"chaos suppresses power")} }
                Phase.PRESIDENT_DISCARD -> {verify(g.privateView(id).cards.size==3,"presidential hand");g.presidentDiscard(id,rng.nextInt(3))}
                Phase.CHANCELLOR_ENACT -> {verify(g.privateView(id).cards.size==2,"chancellor hand"); if(s.vetoAvailable && rng.nextBoolean())g.requestVeto(id) else g.enact(id,rng.nextInt(2))}
                Phase.VETO_RESPONSE -> {val yes=rng.nextBoolean();g.respondVeto(id,yes);if(yes)acceptedVeto++ else {rejectedVeto++;verify(!g.publicState().vetoAvailable,"veto denial final")}}
                Phase.EXECUTIVE -> { val power=s.power!!;powers.add(power);g.usePower(id,if(power==Power.PEEK)null else s.eligible.random(rng)) }
                Phase.SECRET_RESULT -> {val v=g.privateView(id);verify(if(s.power==Power.PEEK)v.cards.size==3 else v.loyalty!=null && v.role==null,"power result restricted");g.acknowledgeResult(id)}
                else -> error("unexpected")
            }
        }
        verify(g.conserved(),"end conservation"); verify(g.revealFinalRoles()==roles,"final roles"); endings.add(g.publicState().reason!!)
    }
    verify(endings.size==4,"all endings"); verify(powers.size==4,"all powers");verify(acceptedVeto>0 && rejectedVeto>0 && chaos>0,"veto and chaos coverage")
    println("PASS: 1500 seeded matches; $checks assertions; endings=$endings; powers=$powers; accepted veto=$acceptedVeto; rejected veto=$rejectedVeto; chaos=$chaos")
}
