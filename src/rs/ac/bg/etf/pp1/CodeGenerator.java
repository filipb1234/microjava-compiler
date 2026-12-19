package rs.ac.bg.etf.pp1;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

import rs.ac.bg.etf.pp1.ast.*;
import rs.etf.pp1.mj.runtime.Code;
import rs.etf.pp1.symboltable.Tab;
import rs.etf.pp1.symboltable.concepts.Obj;

public class CodeGenerator extends VisitorAdaptor {
	
	private int mainPC;
	
	public int getmainPc() {
		return this.mainPC;
	}
	
	private void initializePredeclaredMethods() {
        // 'ord' and 'chr' are the same code.
        Obj ordMethod = Tab.find("ord");
        Obj chrMethod = Tab.find("chr");
        ordMethod.setAdr(Code.pc);
        chrMethod.setAdr(Code.pc);
        Code.put(Code.enter);
        Code.put(1);
        Code.put(1);
        Code.put(Code.load_n);
        Code.put(Code.exit);
        Code.put(Code.return_);
 
        Obj lenMethod = Tab.find("len");
        lenMethod.setAdr(Code.pc);
        Code.put(Code.enter);
        Code.put(1);
        Code.put(1);
        Code.put(Code.load_n);
        Code.put(Code.arraylength);
        Code.put(Code.exit);
        Code.put(Code.return_);
 
    }
	
	CodeGenerator() {
		this.initializePredeclaredMethods();
	}
	
	/*DEKLARACIJE METODA*/
	
	@Override
	public void visit(MethodReturnAndName_type methRetAndName_type) {
		methRetAndName_type.obj.setAdr(Code.pc);
		if(methRetAndName_type.getI2().equalsIgnoreCase("main"))
			this.mainPC = Code.pc;
		
		Code.put(Code.enter);
		Code.put(methRetAndName_type.obj.getLevel()); //b1
		Code.put(methRetAndName_type.obj.getLocalSymbols().size()); //b2
	}
	
	@Override
	public void visit(MethodReturnAndName_void methRetAndName_void) {
		methRetAndName_void.obj.setAdr(Code.pc);
		if(methRetAndName_void.getI1().equalsIgnoreCase("main"))
			this.mainPC = Code.pc;
		
		Code.put(Code.enter);
		Code.put(methRetAndName_void.obj.getLevel()); //b1
		Code.put(methRetAndName_void.obj.getLocalSymbols().size()); //b2
	}
	
	@Override
	public void visit(MethodDecl methodDecl) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	
	
	//Designator statements
	
	@Override
	public void visit(DesignatorStatement_assign designatorStatement_assign) {
		Code.store(designatorStatement_assign.getDesignator().obj);
	}
	
	@Override
	public void visit(DesignatorStatement_meth designatorStatement_meth) {
		int offset = designatorStatement_meth.getDesignator().obj.getAdr() - Code.pc;
		Code.put(Code.call);
		Code.put2(offset);
		
		if(designatorStatement_meth.getDesignator().obj.getType() != Tab.noType)
			Code.put(Code.pop);
	}
	
	@Override
	public void visit(DesignatorStatement_inc designatorStatement_inc) {
		if(designatorStatement_inc.getDesignator().obj.getKind() == Obj.Elem)
			Code.put(Code.dup2);
		Code.load(designatorStatement_inc.getDesignator().obj);
		Code.loadConst(1);
		Code.put(Code.add);
		Code.store(designatorStatement_inc.getDesignator().obj);
	}
	
	@Override
	public void visit(DesignatorStatement_dec designatorStatement_dec) {
		if(designatorStatement_dec.getDesignator().obj.getKind() == Obj.Elem)
			Code.put(Code.dup2);
		Code.load(designatorStatement_dec.getDesignator().obj);
		Code.loadConst(1);
		Code.put(Code.sub);
		Code.store(designatorStatement_dec.getDesignator().obj);
	}
	
	@Override
	public void visit(DesignatorStatement_findany designatorStatement_findany) {
		Obj dest = designatorStatement_findany.getDesignator().obj;
	    Obj arr  = designatorStatement_findany.getDesignatorArrayName().obj;
	    boolean isChar = arr.getType().getElemType().equals(Tab.charType);
	    int elemLoad = isChar ? Code.baload : Code.aload;

	    Code.loadConst(0);
	    Code.store(dest);                        // dest=false;  ..., x
	    Code.loadConst(0);                       // ..., x, i
	    
	    int loop = Code.pc;
	    
	    // uslov i < len
	    Code.put(Code.dup);                      // ..., x, i, i
	    Code.load(arr);                          // ..., x, i, i, ref
	    Code.put(Code.arraylength);              // ..., x, i, i, len
	    Code.putFalseJump(Code.lt, 0);           // ..., x, i
	    int exit = Code.pc - 2;
	    
	    // arr[i]
	    Code.put(Code.dup);                      // ..., x, i, i
	    Code.load(arr);                          // ..., x, i, i, ref
	    Code.put(Code.dup_x1);                   // ..., x, i, ref, i, ref
	    Code.put(Code.pop);                      // ..., x, i, ref, i
	    Code.put(elemLoad);                      // ..., x, i, arr[i]
	    
	    // reorganizacija + i++
	    Code.put(Code.dup_x2);                   // ..., arr[i], x, i, arr[i]
	    Code.put(Code.pop);                      // ..., arr[i], x, i
	    Code.loadConst(1);                       // ..., arr[i], x, i, 1
	    Code.put(Code.add);                      // ..., arr[i], x, i+1
	    Code.put(Code.dup_x2);                   // ..., i+1, arr[i], x, i+1
	    Code.put(Code.pop);                      // ..., i+1, arr[i], x

	    // sacuvaj x, uporedi
	    Code.put(Code.dup_x2);                   // ..., x, i+1, arr[i], x
	    Code.putFalseJump(Code.eq, 0);           // razliciti->skok; skida (arr[i],x)
	    int continueLoop = Code.pc - 2;          // ..., x, i+1
	    
	    // JEDNAKI -> nadjeno
	    Code.put(Code.pop);                      // ..., x
	    Code.put(Code.pop);                      // ...
	    Code.loadConst(1);
	    Code.store(dest);                        // dest=true
	    Code.putJump(0);
	    int doneJump = Code.pc - 2;
	    
	    // RAZLICITI -> nastavi
	    Code.fixup(continueLoop);                // ..., x, i+1
	    Code.putJump(loop);
	    
	    // IZLAZ (i>=len)
	    Code.fixup(exit);                        // ..., x, i
	    Code.put(Code.pop);                      // ..., x
	    Code.put(Code.pop);                      // ...

	    Code.fixup(doneJump);                    // spoj
	    
		
	}
	
	// MAP
	private int mapLoopAddr;
	private int mapExitFix;
	
	@Override
	public void visit(MapMarker mapMarker) {
		DesignatorStatement_map m = (DesignatorStatement_map) mapMarker.getParent();
		Obj destArr = m.getDesignator().obj;
	    Obj srcArr  = m.getDesignatorArrayName().obj;
	    Obj ident   = m.getMapIdent().obj;
	    boolean srcChar  = srcArr.getType().getElemType().equals(Tab.charType);
	    boolean destChar = destArr.getType().getElemType().equals(Tab.charType);
	    
	    // ---- destArr = new [srcArr.length] ----      STEK:
	    Code.load(srcArr);                           // ref
	    Code.put(Code.arraylength);                  // len
	    Code.put(Code.newarray);
	    Code.put(destChar ? 0 : 1);                  // adr
	    Code.store(destArr);                         // (prazno)
	    
	    // ---- i = 0 ----
	    Code.loadConst(0);                           // i

	    mapLoopAddr = Code.pc;                       // <<< LOOP
	    
	    // ---- uslov: i < srcArr.length ----
	    Code.put(Code.dup);                          // i i
	    Code.load(srcArr);                           // i i ref
	    Code.put(Code.arraylength);                  // i i len
	    Code.putFalseJump(Code.lt, 0);               // i         (i>=len -> izlaz)
	    mapExitFix = Code.pc - 2;
	    
	    
	    // ---- ident = srcArr[i] ----
	    Code.put(Code.dup);                          // i i
	    Code.load(srcArr);                           // i i ref
	    Code.put(Code.dup_x1);                       // i ref i ref
	    Code.put(Code.pop);                          // i ref i
	    Code.put(srcChar ? Code.baload : Code.aload);// i elem
	    Code.store(ident);                           // i         (ident = elem)
	    
	    // ---- pripremi (destRef, i) za astore posle Expr ----
	    Code.put(Code.dup);                          // i i
	    Code.load(destArr);                          // i i dref
	    Code.put(Code.dup_x1);                       // i dref i dref
	    Code.put(Code.pop);                          // i dref i
	    // Expr (lambda telo) se generise ODMAH POSLE ovoga
	    // i ostavlja rezultat na vrhu: i dref i res
	    
	}
	
	@Override
	public void visit(DesignatorStatement_map designatorStatement_map) {
		Obj destArr = designatorStatement_map.getDesignator().obj;
	    boolean destChar = destArr.getType().getElemType().equals(Tab.charType);
	    
	    // stek: i dref i res
	    Code.put(destChar ? Code.bastore : Code.astore);  // i    (destArr[i] = res)
	    
	    // i++
	    Code.loadConst(1);                                // i 1
	    Code.put(Code.add);                               // i+1
	    
	    Code.putJump(mapLoopAddr);                        // nazad na LOOP (invarijanta: i)
	    
	    // ---- IZLAZ ----
	    Code.fixup(mapExitFix);                           // jcc sa uslova slece ovde; stek: i
	    Code.put(Code.pop);                               // (prazno)
	}
	
	//Single statements
	
	@Override
	public void visit(SingleStatement_print1 singleStatement_print1) {
		Code.loadConst(0);
		if(singleStatement_print1.getExpr().struct.equals(Tab.charType))
			Code.put(Code.bprint);
		else
			Code.put(Code.print);
		
	}
	
	@Override
	public void visit(SingleStatement_print2 singleStatement_print2) {
		Code.loadConst(singleStatement_print2.getN2());
		if(singleStatement_print2.getExpr().struct.equals(Tab.charType))
			Code.put(Code.bprint);
		else
			Code.put(Code.print);
		
	}
	
	@Override
	public void visit(SingleStatement_returnnone singleStatement_returnnone) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	
	@Override
	public void visit(SingleStatement_returnexpr singleStatement_returnexpr) {
		Code.put(Code.exit);
		Code.put(Code.return_);
	}
	
	@Override
	public void visit(SingleStatement_read singleStatement_read) {
		if(singleStatement_read.getDesignator().obj.getType().equals(Tab.charType))
			Code.put(Code.bread);
		else
			Code.put(Code.read);
		Code.store(singleStatement_read.getDesignator().obj);
	}
	
	//Break i Continue single statements
	
		private Stack<List<Integer>> breakJump = new Stack<>();
		private Stack<List<Integer>> continueJumps = new Stack<>();
		
		@Override
		public void visit(SingleStatement_break singleStatement_break) {
			Code.putJump(0);
			breakJump.peek().add(Code.pc - 2);
		}
		
		@Override
		public void visit(SingleStatement_continue singleStatement_continue) {
			Code.putJump(0);
			continueJumps.peek().add(Code.pc - 2);
		}
	//Single statement FOR
	private Stack<Integer> forCondAddr = new Stack<>();   // adresa pocetka uslova (cilj skoka unazad)
	private Stack<Integer> forStepAddr = new Stack<>();   // adresa pocetka step-a
	private Stack<Integer> forSkipStep = new Stack<>();   // placeholder: jmp preko step-a na telo
	private Stack<Integer> forHasCond  = new Stack<>();   // 1 ako for ima uslov, 0 ako je prazan
	
	@Override
	public void visit(ForCondMarker forCondMarker) {
		forCondAddr.push(Code.pc);
		breakJump.push(new ArrayList<Integer>());        // nova lista break-ova ove petlje
	    continueJumps.push(new ArrayList<Integer>()); 	// nova lista continua ove petlje
		
	}
	
	@Override
	public void visit(ConditionFor_yes conditionFor_yes) {
		Code.putJump(0);                 // preskoci step -> telo (prvi prolaz)
	    forSkipStep.push(Code.pc - 2);
	    forStepAddr.push(Code.pc);       // step pocinje ovde
	    forHasCond.push(1);	
	}
	
	@Override
	public void visit(ConditionFor_e conditionFor_e) {
	    // nema uslova -> beskonacna petlja (izlaz samo preko break)
	    Code.putJump(0);                 // preskoci step -> telo
	    forSkipStep.push(Code.pc - 2);
	    forStepAddr.push(Code.pc);       // step pocinje ovde
	    forHasCond.push(0);
	}
	
	@Override
	public void visit(ForBodyMarker forBodyMarker) {
	    Code.putJump(forCondAddr.pop());     // posle step -> nazad na uslov
	    Code.fixup(forSkipStep.pop());       // preskoci-step skok -> pocetak tela (trenutni pc)
	}
	
	@Override
	public void visit(SingleStatement_for singleStatement_for) {
	    int stepAddr = forStepAddr.pop();

	    // continue -> step (skok UNAZAD; fixup radi samo unapred, pa rucno preko put2)
	    for (Integer patchAddr : continueJumps.pop())
	        Code.put2(patchAddr, stepAddr - patchAddr + 1);

	    Code.putJump(stepAddr);              // posle tela -> step

	    if (forHasCond.pop() == 1)
	        Code.fixup(skipThen.pop());      // uslov netacan -> izlaz iz petlje

	    // break -> izlaz (skok UNAPRED, obican fixup)
	    for (Integer patchAddr : breakJump.pop())
	        Code.fixup(patchAddr);
	}
	
	
	//Factor
	
	@Override
	public void visit(Factor_neg factor) {
	    Code.put(Code.neg);
	}
	
	@Override
	public void visit(AddopTermList_add addopTermList_add) {
		if(addopTermList_add.getAddop() instanceof Addop_plus)
			Code.put(Code.add);
		else if(addopTermList_add.getAddop() instanceof Addop_minus)
			Code.put(Code.sub);
	}
	
	@Override
	public void visit(FactorListMul_mul factorListMul_mul) {
		if(factorListMul_mul.getMulop() instanceof Mulop_mul)
			Code.put(Code.mul);
		else if(factorListMul_mul.getMulop() instanceof Mulop_div)
			Code.put(Code.div);
		else if(factorListMul_mul.getMulop() instanceof Mulop_rem)
			Code.put(Code.rem);
	}
	
	@Override
	public void visit(FactorSub_designator factorSub_designator) {
	    if (!(factorSub_designator.getDesignator() instanceof Designator_length))
	        Code.load(factorSub_designator.getDesignator().obj);
	}
	
	@Override
	public void visit(FactorSub_number factorSub_n) {
		Code.loadConst(factorSub_n.getN1());
	}
	
	@Override
	public void visit(FactorSub_character factorSub_c) {
		Code.loadConst(factorSub_c.getC1());
	}
	
	@Override
	public void visit(FactorSub_bool factorSub_b) {
		Code.loadConst(factorSub_b.getB1());
	}
	
	@Override
	public void visit(FactorSub_newarray factorSub_newarray) {
		Code.put(Code.newarray);
		if(factorSub_newarray.getType().struct.equals(Tab.charType))
			Code.put(0);
		else
			Code.put(1);
	}
	
	@Override
	public void visit(FactorSub_method factorSub_method) {
		int offset = factorSub_method.getDesignator().obj.getAdr() - Code.pc;
		Code.put(Code.call);
		Code.put2(offset);
	}
	
	
	//Designator
	
	@Override
	public void visit(DesignatorArrayName designatorArrayName) {
	    SyntaxNode parent = designatorArrayName.getParent();
	    // U find/map ref niza ucitavam rucno (kontrolisano), pa ovde preskacem load
	    if (parent instanceof DesignatorStatement_findany || parent instanceof DesignatorStatement_map)
	        return;
	    Code.load(designatorArrayName.obj);
	}
	
	@Override
	public void visit(Designator_length designator_length) {
	    Code.put(Code.arraylength);
	}
	
	
	//CONDITION
	
	
	private int returnRelOp(Relop relop) {
		if(relop instanceof Relop_eq)
			return Code.eq;
		else if(relop instanceof Relop_ne)
			return Code.ne;
		else if(relop instanceof Relop_lt)
			return Code.lt;
		else if(relop instanceof Relop_le)
			return Code.le;
		else if(relop instanceof Relop_gt)
			return Code.gt;
		else if(relop instanceof Relop_ge)
			return Code.ge;
		else
			return 0;
	}
	
	private Stack<Integer> skipCondFact = new Stack<>();
	private Stack<Integer> skipCondition = new Stack<>();
	private Stack<Integer> skipThen = new Stack<>();
	private Stack<Integer> skipElse = new Stack<>();
	
	@Override
	public void visit(CondFact_single condFact_single) {
		Code.loadConst(0);
		Code.putFalseJump(Code.ne, 0); //netacna
		skipCondFact.push(Code.pc - 2);
		//tacna
	}
	
	@Override
	public void visit(CondFact_double condFact_double) {
		Code.putFalseJump(returnRelOp(condFact_double.getRelop()), 0); //netacna
		skipCondFact.push(Code.pc - 2);
		//tacna
	}
	
	@Override
	public void visit(CondTerm condTerm) {
		//tacne
		Code.putJump(0); //tacne bacamo na THEN
		skipCondition.push(Code.pc - 2);
		//ovde vracam netacne
		while(!skipCondFact.empty())
			Code.fixup(skipCondFact.pop());
		//netacne
	}
	
	@Override
	public void visit(Condition condition) {
		//netcni
		Code.putJump(0); //netacne bacamo na ELSE
		skipThen.push(Code.pc - 2);
		//THEN
		while(!skipCondition.empty())
			Code.fixup(skipCondition.pop());
		//tacne
		
	}
	
	@Override
	public void visit(ElseStatement_no elseStatement_no) {
		//tacne
		Code.fixup(skipThen.pop());
		//tacne + netacne
	}
	
	@Override
	public void visit(Else else_) {
		//tacne
		Code.putJump(0); //tacne bacamo na kraj ELSE
		skipElse.push(Code.pc - 2);
		Code.fixup(skipThen.pop());
		//netacne
	}
	
	@Override
	public void visit(ElseStatement_yes elseStatement_yes) {
		//netcane
		Code.fixup(skipElse.pop()); //varacamo tacne koji su preskocili ELSE
		//netacne + tacne
	}
	
	/* EXPR TERNARNI */
	
	private Stack<Integer> ternEnd = new Stack<>();
	
	@Override
	public void visit(TernThenMarker ternThenMarker) {
	    // visit(Condition) se upravo izvrsio:
	    //   - "netacno" je na skipThen (placeholder jmp -> treba na Expr2)
	    //   - "tacno" pada dole -> ovde pocinje Expr1
	    // Ne radimo nista: Expr1 se generise odmah ispod (tacna grana pada u njega).
	}

	@Override
	public void visit(TernElseMarker ternElseMarker) {
	    // Expr1 je upravo generisan, njegova vrednost je na steku.
	    // Sad: preskoci Expr2 (jmp na kraj), pa netacno (skipThen) -> pocetak Expr2.
	    Code.putJump(0);                 // tacna grana preskace Expr2 -> kraj
	    ternEnd.push(Code.pc - 2);
	    Code.fixup(skipThen.pop());      // netacno -> pocetak Expr2 (trenutni pc)
	}

	@Override
	public void visit(Expr_logical_condtion expr_logical_condtion) {
	    // Expr2 je upravo generisan, njegova vrednost je na steku.
	    Code.fixup(ternEnd.pop());       // "preskoci Expr2" skok -> kraj (trenutni pc)
	    // rezultat (Expr1 ili Expr2) je na steku
	}

}
