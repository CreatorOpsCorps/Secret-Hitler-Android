package org.jmc.secrethitler

import kotlin.random.Random
import kotlin.math.abs

enum class Difficulty(val error: Double) { EASY(.30), NORMAL(.12), HARD(.03) }
enum class Personality(val caution: Double, val bluff: Double) {
    ANALYST(.8,.25), DIPLOMAT(.55,.55), SKEPTIC(.95,.35), OPPORTUNIST(.25,.8), LOYALIST(.45,.15), CONTRARIAN(.7,.7)
}
sealed interface BotMove {
    data object Acknowledge: BotMove
    data class Target(val id:Int): BotMove
    data class Vote(val yes:Boolean): BotMove
    data class Card(val index:Int): BotMove
    data object Veto: BotMove
    data class VetoReply(val accept:Boolean): BotMove
    data object Peek: BotMove
}
/** No Game reference, role oracle, or hidden deck. Each bot has its own memory and RNG. */
class Bot(val id:Int, val personality:Personality, private val difficulty:Difficulty, private val rng:Random) {
    private var role:Role?=null
    private var allies:Map<Int,Role> = emptyMap()
    private val investigations=mutableMapOf<Int,Policy>()
    private val knownNotHitler=mutableSetOf<Int>()
    private var peek:List<Policy> = emptyList()
    private var peekObservationCount=0
    private fun liberal() = requireNotNull(role)==Role.LIBERAL
    private fun desired()=if(liberal()) Policy.LIBERAL else Policy.FASCIST
    private fun suspicion(s:PublicState, target:Int):Double {
        if(target==id) return if(liberal()) -5.0 else 5.0
        if(target in allies) return 5.0
        investigations[target]?.let { return if(it==Policy.LIBERAL) -4.0 else 4.0 }
        var score=0.0
        for(o in s.observations) when(o) {
            is Observation.Enacted -> if(!o.chaos && (o.president==target || o.nominee==target)) score += if(o.policy==Policy.FASCIST) .65 else -.85
            is Observation.Election -> if(o.nominee in allies && o.votes[target]==true && s.fascist>=3) score+=.15
            else -> Unit
        }
        return score.coerceIn(-3.0,3.0)
    }
    private fun risk(s:PublicState,target:Int):Double = if(target in knownNotHitler || s.observations.any{it is Observation.NotHitler && it.seat==target}) 0.0 else when {
        allies[target]==Role.HITLER || target==id && role==Role.HITLER -> 10.0
        allies[target]==Role.FASCIST || investigations[target]==Policy.LIBERAL || target==id && role!=Role.HITLER -> 0.0
        else -> 1.0 + suspicion(s,target).coerceIn(-.8,3.0)*.3
    }
    private fun choose(s:PublicState, score:(Int)->Double):Int {
        require(s.eligible.isNotEmpty())
        if(rng.nextDouble()<difficulty.error) return s.eligible.random(rng)
        return s.eligible.maxBy { score(it)+rng.nextDouble()*.35 }
    }
    fun decide(s:PublicState, v:PrivateView):BotMove {
        require(s.nextActor==id && s.seats.any{it.id==id && it.alive})
        s.observations.filterIsInstance<Observation.NotHitler>().forEach{knownNotHitler.add(it.seat)}
        if(peek.isNotEmpty() && s.observations.size!=peekObservationCount) peek=emptyList()
        if(s.phase==Phase.ROLES) { check(role==null); role=requireNotNull(v.role); allies=v.allies.toMap(); return BotMove.Acknowledge }
        check(role!=null)
        return when(s.phase) {
            Phase.NOMINATE -> BotMove.Target(choose(s){ t -> if(liberal()) -suspicion(s,t)-(if(s.fascist>=3) risk(s,t)*personality.caution*2 else 0.0) else if(s.fascist>=3 && allies[t]==Role.HITLER) 20.0 else suspicion(s,t) })
            Phase.VOTE -> {
                val t=requireNotNull(s.nominee)
                val trust=suspicion(s,s.president)*.35+suspicion(s,t)*.65
                val knownWin=s.fascist>=3 && (allies[t]==Role.HITLER || t==id && role==Role.HITLER)
                val danger=if(s.fascist>=3) risk(s,t)*personality.caution else 0.0
                val forecast=if(peek.isEmpty()) 0.0 else if(peek.count{it==desired()}>=2) .5 else -.5
                val score=(if(liberal()) .75-trust-danger else .75+trust+(if(knownWin) 20.0 else 0.0))+forecast
                BotMove.Vote(if(knownWin) true else if(rng.nextDouble()<difficulty.error) rng.nextBoolean() else score+(if(s.tracker==2) .8 else 0.0) > rng.nextDouble()-.5)
            }
            Phase.PRESIDENT_DISCARD -> {
                val preferred=if(!liberal() && s.fascist<3 && s.liberal<4 && rng.nextDouble()<personality.bluff*.18) Policy.LIBERAL else desired()
                BotMove.Card(v.cards.indices.firstOrNull{v.cards[it]!=preferred} ?: 0)
            }
            Phase.CHANCELLOR_ENACT -> {
                val wanted=v.cards.indexOf(desired())
                if(wanted<0 && s.vetoAvailable) BotMove.Veto else BotMove.Card(if(wanted>=0) wanted else 0)
            }
            Phase.VETO_RESPONSE -> BotMove.VetoReply(if(liberal()) s.tracker<2 || s.fascist==5 else s.liberal==4 || s.tracker==2 || rng.nextDouble()<.2)
            Phase.EXECUTIVE -> when(s.power) {
                Power.PEEK -> BotMove.Peek
                Power.INVESTIGATE -> BotMove.Target(choose(s){ t -> if(t in allies || t in investigations) -10.0 else -abs(suspicion(s,t)) })
                Power.SPECIAL_ELECTION -> BotMove.Target(choose(s){t -> if(liberal()) -suspicion(s,t) else if(allies[t]==Role.FASCIST) 10.0 else suspicion(s,t)})
                Power.EXECUTE -> BotMove.Target(choose(s){t -> if(liberal()) suspicion(s,t)+risk(s,t)*2 else if(allies[t]==Role.HITLER) -100.0 else if(allies[t]==Role.FASCIST) -20.0 else -suspicion(s,t) })
                null -> error("Missing power")
            }
            Phase.SECRET_RESULT -> { v.investigatedSeat?.let{investigations[it]=requireNotNull(v.loyalty)}; if(v.cards.isNotEmpty()){peek=v.cards.toList();peekObservationCount=s.observations.size}; BotMove.Acknowledge }
            else -> error("No bot action")
        }
    }
    /** Public-only discussion; never reports a private card hand, role or ballot. */
    fun comment(s:PublicState):String? {
        if(role==null || s.phase!=Phase.NOMINATE || s.nextActor==id || s.seats.none{it.id==id&&it.alive}) return null
        val targets=s.eligible.filter{it!=id}; if(targets.isEmpty()) return null
        val target=if(liberal()) targets.maxBy{suspicion(s,it)} else targets.filter{it !in allies}.minByOrNull{suspicion(s,it)}?:return null
        val name=s.seats.first{it.id==target}.name
        return when(personality){
            Personality.ANALYST -> "Let's review $name's voting record before choosing."
            Personality.DIPLOMAT -> "I'd like to hear $name's case before we vote."
            Personality.SKEPTIC -> "I'm not ready to trust $name yet."
            Personality.OPPORTUNIST -> "We should consider a different government from $name."
            Personality.LOYALIST -> "We need to agree on a government before chaos takes over."
            Personality.CONTRARIAN -> "Why are we assuming $name is a safe choice?"
        }
    }
}
/** Trusted local adapter: obtains exactly one authorized view and dispatches validated moves. */
class BotTable(val bots:Map<Int,Bot>) {
    fun isBot(id:Int?)=id!=null && id in bots
    fun step(game:Game):Boolean {
        val s=game.publicState(); val id=s.nextActor?:return false; val bot=bots[id]?:return false
        when(val move=bot.decide(s,game.privateView(id))) {
            BotMove.Acknowledge -> if(s.phase==Phase.ROLES) game.acknowledgeRole(id) else game.acknowledgeResult(id)
            is BotMove.Target -> if(s.phase==Phase.NOMINATE) game.nominate(id,move.id) else game.usePower(id,move.id)
            is BotMove.Vote -> game.vote(id,move.yes)
            is BotMove.Card -> if(s.phase==Phase.PRESIDENT_DISCARD) game.presidentDiscard(id,move.index) else game.enact(id,move.index)
            BotMove.Veto -> game.requestVeto(id)
            is BotMove.VetoReply -> game.respondVeto(id,move.accept)
            BotMove.Peek -> game.usePower(id)
        }; return true
    }
    fun discussion(s:PublicState):List<String> = bots.entries.sortedBy{it.key}.mapNotNull{(id,bot)->bot.comment(s)?.let{"${s.seats[id].name}: $it"}}
}
