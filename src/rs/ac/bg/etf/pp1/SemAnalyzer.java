package rs.ac.bg.etf.pp1;

import java.util.ArrayList;
import java.util.List;

import org.apache.log4j.Logger;

import rs.ac.bg.etf.pp1.ast.*;
import rs.etf.pp1.symboltable.Tab;
import rs.etf.pp1.symboltable.concepts.Obj;
import rs.etf.pp1.symboltable.concepts.Struct;
import rs.etf.pp1.symboltable.visitors.DumpSymbolTableVisitor;

public class SemAnalyzer extends VisitorAdaptor {
	
	private boolean errorDetected = false;
	Logger log = Logger.getLogger(getClass());
	private Obj currentProgam;
	private Struct currentType;
	private int constant;
	private Struct constantType;
	private Struct boolType = Tab.find("bool").getType();
	private Obj mainMethod;
	private Obj currentMethod;
	private boolean returnHappend;
	private int loopCnt = 0;
	int nVars;
	
	//helper funkcije
	
	private List<Struct> getFormalParams(Obj meth) {
	    List<Struct> fp = new ArrayList<>();
	    int n = meth.getLevel();
	    for (Obj local : meth.getLocalSymbols()) {
	        if (fp.size() >= n) break;
	        fp.add(local.getType());
	    }
	    return fp;
	}
	
	private String dumpObj(Obj obj) {
	    DumpSymbolTableVisitor v = new DumpSymbolTableVisitor();
	    obj.accept(v);
	    return v.getOutput().trim();
	}

	private void reportUse(Obj obj, SyntaxNode node) {
	    report_info("Detektovano koriscenje simbola '" + obj.getName() + "': " + dumpObj(obj), node);
	}

	/* LOG MESSAGES */
	public void report_error(String message, SyntaxNode info) {
		errorDetected  = true;
		StringBuilder msg = new StringBuilder(message);
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.error(msg.toString());
	}

	public void report_info(String message, SyntaxNode info) {
		StringBuilder msg = new StringBuilder(message); 
		int line = (info == null) ? 0: info.getLine();
		if (line != 0)
			msg.append (" na liniji ").append(line);
		log.info(msg.toString());
	}
	
	public boolean passed() {
		return !errorDetected;
	}
	
	
	/* SEMANTIC PASS CODE */

	@Override
	public void visit(ProgramName programName) {
		currentProgam = Tab.insert(Obj.Prog, programName.getI1(), Tab.noType);
		Tab.openScope();
	}
	
	@Override
	public void visit(Program program) {
		nVars = Tab.currentScope().getnVars();
		Tab.chainLocalSymbols(currentProgam);
		Tab.closeScope();
		currentProgam = null;
		
		if(mainMethod == null || mainMethod.getLevel() > 0)
			report_error("Program nema adekvatnu main metodu", program);
	}
	
	/* CONST DECLARATIONS */
	@Override
	public void visit(ConDecl conDecl) {
		Obj conObj = Tab.find(conDecl.getI1());
		if(conObj != Tab.noObj) {
			report_error("Dvostruka definicija konstante: " + conDecl.getI1(), conDecl);
		}
		else {
			if(constantType.assignableTo(currentType)) {
				conObj = Tab.insert(Obj.Con, conDecl.getI1(), currentType);
				conObj.setAdr(constant);
			}
			else {
				report_error("Neadekvatna dodela konstanti: " + conDecl.getI1(), conDecl);
			}
		}
	}
	
	@Override
	public void visit(Constant_n constant_n) {
		constant = constant_n.getN1();
		constantType = Tab.intType;
	}
	
	@Override
	public void visit(Constant_c constant_c) {
		constant = constant_c.getC1();
		constantType = Tab.charType;
	}
	
	@Override
	public void visit(Constant_b constant_b) {
		constant = constant_b.getB1();
		constantType = boolType;
	}
	
	/* VAR DECLARATIONS */
	@Override
	public void visit(VarDecl_var varDecl_var) {
		Obj varObj = null;
		if(currentMethod == null)
			varObj = Tab.find(varDecl_var.getI1());
		else
			varObj = Tab.currentScope().findSymbol(varDecl_var.getI1());
		
		if(varObj == null || varObj == Tab.noObj) {
			varObj = Tab.insert(Obj.Var, varDecl_var.getI1(), currentType);	
		}
		else{
			report_error("Dvostruka definicija promenljiva: " + varDecl_var.getI1(), varDecl_var);
		}
	}
	
	@Override
	public void visit(VarDecl_array varDecl_array) {
		Obj varObj = null;
		if(currentMethod == null)
			varObj = Tab.find(varDecl_array.getI1());
		else
			varObj = Tab.currentScope().findSymbol(varDecl_array.getI1());
		
		if(varObj == null || varObj == Tab.noObj) {
			varObj = Tab.insert(Obj.Var, varDecl_array.getI1(), new Struct(Struct.Array, currentType));
		}
		else{
			report_error("Dvostruka definicija promenljiva: " + varDecl_array.getI1(), varDecl_array);
		}
	}
	
	/* METHOD DECLARATIONS */
	@Override
	public void visit(MethodReturnAndName_void methRetAndName_void) {
	    String name = methRetAndName_void.getI1();
	    if (Tab.currentScope().findSymbol(name) != null)
	        report_error("Dvostruka definicija imena: " + name, methRetAndName_void);

	    methRetAndName_void.obj = currentMethod = Tab.insert(Obj.Meth, name, Tab.noType);
	    Tab.openScope();
	    
	    if (name.equals("main"))                     // tacan main (ne ignoreCase)
	        mainMethod = currentMethod;
	}

	@Override
	public void visit(MethodReturnAndName_type methRetAndName_type) {
	    String name = methRetAndName_type.getI2();
	    if (Tab.currentScope().findSymbol(name) != null)
	        report_error("Dvostruka definicija imena: " + name, methRetAndName_type);

	    methRetAndName_type.obj = currentMethod = Tab.insert(Obj.Meth, name, currentType);
	    Tab.openScope();
	}
	
	@Override
	public void visit(MethodDecl methodDecl) {
		Tab.chainLocalSymbols(currentMethod);
		Tab.closeScope();
		if(currentMethod.getType() != Tab.noType && !returnHappend)
			report_error("Ne postoji iskaz return unutar metode: " + currentMethod.getName(), methodDecl);
		currentMethod = null;
		returnHappend = false;
	}
	
	/* FORMPAR DECLARATIONS */
	@Override
	public void visit(FormPar_var formPar_var) {
		Obj varObj = null;
		if(currentMethod == null)
			report_error("Semanticka greska. [FormPar_var]", formPar_var);
		else
			varObj = Tab.currentScope().findSymbol(formPar_var.getI2());
		
		if(varObj == null || varObj == Tab.noObj) {
			varObj = Tab.insert(Obj.Var, formPar_var.getI2(), currentType);
			varObj.setFpPos(1);
			currentMethod.setLevel(currentMethod.getLevel() + 1);
		}
		else{
			report_error("Dvostruka definicija formalnog parametra: " + formPar_var.getI2(), formPar_var);
		}
	}
	
	@Override
	public void visit(FormPar_array formPar_array) {
		Obj varObj = null;
		if(currentMethod == null)
			report_error("Semanticka greska. [FormPar_var]", formPar_array);
		else
			varObj = Tab.currentScope().findSymbol(formPar_array.getI2());
		
		if(varObj == null || varObj == Tab.noObj) {
			varObj = Tab.insert(Obj.Var, formPar_array.getI2(), new Struct(Struct.Array, currentType));
			varObj.setFpPos(1);
			currentMethod.setLevel(currentMethod.getLevel() + 1);
		}
		else{
			report_error("Dvostruka definicija formalnog parametra: " + formPar_array.getI2(), formPar_array);
		}
	}
	
	@Override
	public void visit(Type type) {
		Obj typeObj = Tab.find(type.getI1());
		if(typeObj == Tab.noObj) {
			report_error("Nepostojeci tip podatka: " + type.getI1(), type);
			type.struct = currentType = Tab.noType;
		}
		else if(typeObj.getKind() != Obj.Type) {
			report_error("Neadekvatan tip podatka: " + type.getI1(), type);
			type.struct = currentType = Tab.noType;
		}
		else
			type.struct = currentType = typeObj.getType();
	}
	
	/* KONTEKSTNA PRAVILA */
	
	/* designator */ 
	
	@Override
	public void visit(Designator_var designator_var) {
		Obj varObj = Tab.find(designator_var.getI1());
		if(varObj == Tab.noObj) {
			report_error("Pristup nedefinisanoj promenljivi: " + designator_var.getI1(), designator_var);
			designator_var.obj = Tab.noObj;
		}
		else if(varObj.getKind() != Obj.Var && varObj.getKind() != Obj.Con && varObj.getKind() != Obj.Meth) {
			report_error("Neadekvatna promenljiva: " + designator_var.getI1(), designator_var);
			designator_var.obj = Tab.noObj;
		}
		else {
			designator_var.obj = varObj;
			if (varObj.getKind() == Obj.Var || varObj.getKind() == Obj.Con) 
	            reportUse(varObj, designator_var);
		}
	}
	
	@Override
	public void visit(Designator_arr_elem designator_arr_elem) {
		Obj arrObj = designator_arr_elem.getDesignatorArrayName().obj;
		if(arrObj == Tab.noObj)
			designator_arr_elem.obj = Tab.noObj;
		else if(!designator_arr_elem.getExpr().struct.equals(Tab.intType)) {
			report_error("Indeksiranje sa ne int vrednosti. [Designator_elem]", designator_arr_elem);
			designator_arr_elem.obj = Tab.noObj;
		}
		else {
			designator_arr_elem.obj = new Obj(Obj.Elem, arrObj.getName() + "[$]", arrObj.getType().getElemType());
			reportUse(arrObj, designator_arr_elem); 
		}
	}
	
	@Override
	public void visit(Designator_length designator_length) {
	    Obj arrObj = designator_length.getDesignatorArrayName().obj;
	    if(arrObj == Tab.noObj) {
	        designator_length.obj = Tab.noObj;
	    }
	    else {
	        // read-only int; ne ide u tabelu, pravi se samo kao rezultat designatora
	        designator_length.obj = new Obj(Obj.Con, arrObj.getName() + " length", Tab.intType);
	    }
	}
	
	@Override
	public void visit(DesignatorArrayName designatorArrayName) {
		Obj arrObj = Tab.find(designatorArrayName.getI1());
		if(arrObj == Tab.noObj) {
			report_error("Pristup nedefinisanoj promenljivi niza: " + designatorArrayName.getI1(), designatorArrayName);
			designatorArrayName.obj = Tab.noObj;
		}
		else if(arrObj.getKind() != Obj.Var || arrObj.getType().getKind() != Struct.Array) {
			report_error("Neadekvatna promenljiva niza: " + designatorArrayName.getI1(), designatorArrayName);
			designatorArrayName.obj = Tab.noObj;
		}
		else {
			designatorArrayName.obj = arrObj;
		}
	}
	
	
	
	/* Factor sub */
	
	public void visit(FactorSub_character factorSub_character) {
		factorSub_character.struct = Tab.charType;
	}
	
	public void visit(FactorSub_bool factorSub_bool) {
		factorSub_bool.struct = boolType;
	}
	
	public void visit(FactorSub_number factorSub_number) {
		factorSub_number.struct = Tab.intType;
	}
	
	public void visit(FactorSub_designator factorSub_designator) {
		factorSub_designator.struct = factorSub_designator.getDesignator().obj.getType();
	}
	
	@Override
	public void visit(FactorSub_method factorSub_method) {
		if(factorSub_method.getDesignator().obj.getKind() != Obj.Meth) {
			report_error("Poziv neadekvatne metode: " + factorSub_method.getDesignator().obj.getName(), factorSub_method);
			factorSub_method.struct = Tab.noType;
		}
		else {
			factorSub_method.struct = factorSub_method.getDesignator().obj.getType();
			reportUse(factorSub_method.getDesignator().obj, factorSub_method);
			List<Struct> fpList = getFormalParams(factorSub_method.getDesignator().obj);
			ActParCounter apc = new ActParCounter();
			factorSub_method.getActParList().traverseBottomUp(apc);
			List<Struct> apList = apc.finalActParList;
			//report_info("broj zadatih parametara metode " + factorSub_method.getDesignator().obj.getName() + " je "+ apList.size(), factorSub_method);
			//report_info("broj formalnih parametara metode " + factorSub_method.getDesignator().obj.getName() + " je "+ fpList.size(), factorSub_method);
			
			try {
				if(fpList.size() != apList.size())
					throw new Exception("greska u velicini");
				for(int i = 0; i<fpList.size(); i++) {
					Struct fps = fpList.get(i);
					Struct aps = apList.get(i);
					if(!aps.assignableTo(fps))
						throw new Exception("greska u tipovima");
				}
			} catch (Exception e) {
				report_error("[" + e.getMessage() + "] Nekompatabilnosti u pozivu metode "+ factorSub_method.getDesignator().obj.getName(), factorSub_method);
			}
		}
			
	}
	
	@Override
	public void visit(FactorSub_newarray factorSub_newarray) {
		if(!factorSub_newarray.getExpr().struct.equals(Tab.intType)) {
			report_error("Velicina niza nije int tipa.", factorSub_newarray);
			factorSub_newarray.struct = Tab.noType;
		}
		else
			factorSub_newarray.struct = new Struct(Struct.Array, currentType);
			
	}
	
	@Override
	public void visit(FactorSub_expr factorSub_expr) {
		factorSub_expr.struct = factorSub_expr.getExpr().struct;
	}
	
	/* factor pos and neg */
	
	@Override
	public void visit(Factor_pos factor) {
	    // nema minusa -> samo prosledi tip iz FactorSub
	    factor.struct = factor.getFactorSub().struct;
	}
	
	

	@Override
	public void visit(Factor_neg factor) {
	    // ima minus -> mora biti int
	    if (factor.getFactorSub().struct.equals(Tab.intType)) {
	        factor.struct = Tab.intType;
	    } else {
	        report_error("Negacija ne-int vrednosti", factor);
	        factor.struct = Tab.noType;
	    }
	}
	
	/* EXPR */
	
	@Override
	public void visit(FactorListMul_factor factorListMul_factor) {
		factorListMul_factor.struct = factorListMul_factor.getFactor().struct;
	}
	
	@Override
	public void visit(FactorListMul_mul FactorListMul_mul) {
		Struct left = FactorListMul_mul.getFactorListMul().struct;
		Struct right = FactorListMul_mul.getFactor().struct;
		if(left.equals(Tab.intType) && right.equals(Tab.intType))
			FactorListMul_mul.struct = Tab.intType;
		else {
			report_error("Mulop operacija ne int vrednosti.", FactorListMul_mul);
			FactorListMul_mul.struct = Tab.noType;
		}
	}
	
	@Override
	public void visit(Term term) {
		term.struct = term.getFactorListMul().struct;
	}
	

	@Override
	public void visit(AddopTermList_term addopTermList_term) {
		addopTermList_term.struct = addopTermList_term.getTerm().struct;
	}
	
	@Override
	public void visit(AddopTermList_add addopTermList_add) {
		Struct left = addopTermList_add.getAddopTermList().struct;
		Struct right = addopTermList_add.getTerm().struct;
		if(left.equals(Tab.intType) && right.equals(Tab.intType))
			addopTermList_add.struct = Tab.intType;
		else {
			report_error("Addop operacija ne int vrednosti.", addopTermList_add);
			addopTermList_add.struct = Tab.noType;
		}
	}
	
	@Override
	public void visit(ArithmeticExpr arithmeticExpr) {
		arithmeticExpr.struct = arithmeticExpr.getAddopTermList().struct;
	}
	
	@Override
	public void visit(Expr_arithmetic expr_arithmetic) {
		expr_arithmetic.struct = expr_arithmetic.getArithmeticExpr().struct;
	}
	
	@Override
	public void visit(Expr_logical_condtion expr_logical_condtion) {
	    Struct thenType = expr_logical_condtion.getExpr().struct;    // druga grana (uslov == true)
	    Struct elseType = expr_logical_condtion.getExpr1().struct;   // treca grana (uslov == false)

	    if (thenType.equals(Tab.noType) || elseType.equals(Tab.noType)) {
	        // greska je vec prijavljena dublje -> ne dupliramo poruku
	    	expr_logical_condtion.struct = Tab.noType;
	    } else if (thenType.equals(elseType)) {
	    	expr_logical_condtion.struct = thenType;
	    } else {
	        report_error("Druga i treca grana ternarnog izraza nisu istog tipa", expr_logical_condtion);
	        expr_logical_condtion.struct = Tab.noType;
	    }
	}
	
	/* DESIGNATOR STATEMENTS */ 
	
	public void visit(DesignatorStatement_assign designatorStatement_assign) {
		int kind = designatorStatement_assign.getDesignator().obj.getKind();
		if(kind != Obj.Var && kind != Obj.Elem) 
			report_error("Dodela u neadekvatnu promenljivu: " + designatorStatement_assign.getDesignator().obj.getName(), designatorStatement_assign);
		else if(!designatorStatement_assign.getExpr().struct.assignableTo(designatorStatement_assign.getDesignator().obj.getType()))
			report_error("Neadekvatna dodela vrednosti u promenljivu: " + designatorStatement_assign.getDesignator().obj.getName(), designatorStatement_assign);
	}
	
	@Override
	public void visit(DesignatorStatement_inc designatorStatement_inc) {
		int kind = designatorStatement_inc.getDesignator().obj.getKind();
		if(kind != Obj.Var && kind != Obj.Elem) 
			report_error("Inkrement neadekvatne promenljive: " + designatorStatement_inc.getDesignator().obj.getName(), designatorStatement_inc);
		else if(!designatorStatement_inc.getDesignator().obj.getType().equals(Tab.intType))
			report_error("Inkrement ne int promenljive: " + designatorStatement_inc.getDesignator().obj.getName(), designatorStatement_inc);
	}
	
	@Override
	public void visit(DesignatorStatement_dec designatorStatement_dec) {
		int kind = designatorStatement_dec.getDesignator().obj.getKind();
		if(kind != Obj.Var && kind != Obj.Elem) 
			report_error("Dekrement neadekvatne promenljive: " + designatorStatement_dec.getDesignator().obj.getName(), designatorStatement_dec);
		else if(!designatorStatement_dec.getDesignator().obj.getType().equals(Tab.intType))
			report_error("Dekrement ne int promenljive: " + designatorStatement_dec.getDesignator().obj.getName(), designatorStatement_dec);
	}
	
	@Override
	public void visit(DesignatorStatement_findany designatorStatement_findany) {
	    Obj dest = designatorStatement_findany.getDesignator().obj;          // leva strana
	    Obj arr  = designatorStatement_findany.getDesignatorArrayName().obj; // niz sa desne strane
	    Struct val = designatorStatement_findany.getExpr().struct;           // trazena vrednost

	    // leva strana: promenljiva tipa bool
	    if (dest != Tab.noObj) {
	        if (dest.getKind() != Obj.Var)
	            report_error("FindAny: leva strana mora biti promenljiva: " + dest.getName(), designatorStatement_findany);
	        else if (!dest.getType().equals(boolType))
	            report_error("FindAny: leva strana mora biti tipa bool: " + dest.getName(), designatorStatement_findany);
	    }

	    // desna strana: jednodimenzionalni niz ugradjenog tipa
	    if (arr != Tab.noObj) {
	        Struct elem = arr.getType().getElemType();
	        boolean ugradjen = elem.equals(Tab.intType) || elem.equals(Tab.charType) || elem.equals(boolType);
	        if (!ugradjen)
	            report_error("FindAny: niz mora biti ugradjenog tipa (int/char/bool): " + arr.getName(), designatorStatement_findany);
	        else if (val != Tab.noType && !val.equals(elem))
	            report_error("FindAny: tip izraza ne odgovara tipu elemenata niza", designatorStatement_findany);
	    }
	}
	
	@Override
	public void visit(DesignatorStatement_map designatorStatement_map) {
	    Obj destArr = designatorStatement_map.getDesignator().obj;          // rezultujuci niz (mora biti deklarisan)
	    Obj srcArr  = designatorStatement_map.getDesignatorArrayName().obj; // izvorni niz
	    Obj ident   = Tab.find(designatorStatement_map.getMapIdent().getI1()); 
	    designatorStatement_map.getMapIdent().obj = ident;// <-- PROVERI getter za IDENT
	    Struct exprType = designatorStatement_map.getExpr().struct;         // rezultat lambda izraza

	    Struct srcElem = (srcArr != Tab.noObj) ? srcArr.getType().getElemType() : Tab.noType;

	    // 1) izvorni niz: ugradjeni tip
	    if (srcArr != Tab.noObj) {
	        boolean ugradjen = srcElem.equals(Tab.intType)
	                        || srcElem.equals(Tab.charType)
	                        || srcElem.equals(boolType);
	        if (!ugradjen)
	            report_error("map: niz mora biti ugradjenog tipa (int/char/bool)", designatorStatement_map);
	    }

	    // 2) ident: lok/glob promenljiva istog tipa kao elementi izvornog niza
	    if (ident == Tab.noObj) {
	        report_error("map: promenljiva '" + designatorStatement_map.getMapIdent().getI1() + "' nije definisana", designatorStatement_map);
	    } else if (ident.getKind() != Obj.Var) {
	        report_error("map: '" + designatorStatement_map.getMapIdent().getI1() + "' mora biti promenljiva", designatorStatement_map);
	    } else if (srcArr != Tab.noObj && !ident.getType().equals(srcElem)) {
	        report_error("map: ident mora biti istog tipa kao elementi niza", designatorStatement_map);
	    }

	    // 3) leva strana: deklarisan niz ciji tip elemenata odgovara rezultatu Expr
	    if (destArr != Tab.noObj) {
	        if (destArr.getKind() != Obj.Var || destArr.getType().getKind() != Struct.Array)
	            report_error("map: leva strana mora biti deklarisan niz", designatorStatement_map);
	        else if (exprType != Tab.noType && !exprType.equals(destArr.getType().getElemType()))
	            report_error("map: tip izraza ne odgovara tipu elemenata rezultujuceg niza", designatorStatement_map);
	    }
	}
	
	@Override
	public void visit(DesignatorStatement_meth designatorStatement_meth) {
		if(designatorStatement_meth.getDesignator().obj.getKind() != Obj.Meth)
			report_error("Poziv nepostojece metode metode: " + designatorStatement_meth.getDesignator().obj.getName(), designatorStatement_meth);
		else {
			reportUse(designatorStatement_meth.getDesignator().obj, designatorStatement_meth); 
			List<Struct> fpList = getFormalParams(designatorStatement_meth.getDesignator().obj);
			ActParCounter apc = new ActParCounter();
			designatorStatement_meth.getActParList().traverseBottomUp(apc);
			List<Struct> apList = apc.finalActParList;
			//report_info("broj zadatih parametara metode " + designatorStatement_meth.getDesignator().obj.getName() + " je "+ apList.size(), designatorStatement_meth);
			//report_info("broj formalnih parametara metode " + designatorStatement_meth.getDesignator().obj.getName() + " je "+ fpList.size(), designatorStatement_meth);
			
			try {
				if(fpList.size() != apList.size())
					throw new Exception("greska u velicini");
				for(int i = 0; i<fpList.size(); i++) {
					Struct fps = fpList.get(i);
					Struct aps = apList.get(i);
					if(!aps.assignableTo(fps))
						throw new Exception("greska u tipovima");
				}
			} catch (Exception e) {
				report_error("[" + e.getMessage() + "] Nekompatabilnosti u pozivu metode "+ designatorStatement_meth.getDesignator().obj.getName(), designatorStatement_meth);
			}
		}
	}
	
	/* SINGLE STATEMENTS */
	
	@Override
	public void visit(SingleStatement_read singleStatement_read) {
		int kind = singleStatement_read.getDesignator().obj.getKind();
		Struct type = singleStatement_read.getDesignator().obj.getType();
		if(kind != Obj.Var && kind != Obj.Elem)
			report_error("Read operacija neadekvatne promenljive: " + singleStatement_read.getDesignator().obj.getName(), singleStatement_read);
		else if(!type.equals(Tab.intType) && !type.equals(Tab.charType) && !type.equals(boolType))
			report_error("Read operacija ne int/char/bool promenljive: " + singleStatement_read.getDesignator().obj.getName(), singleStatement_read);
	}
	
	@Override
	public void visit(SingleStatement_print1 singleStatement_print1) {
		Struct type = singleStatement_print1.getExpr().struct;
		if(!type.equals(Tab.intType) && !type.equals(Tab.charType) && !type.equals(boolType))
			report_error("Print operacija ne int/char/bool izraza", singleStatement_print1);
	}
	
	@Override
	public void visit(SingleStatement_print2 singleStatement_print2) {
		Struct type = singleStatement_print2.getExpr().struct;
		if(!type.equals(Tab.intType) && !type.equals(Tab.charType) && !type.equals(boolType))
			report_error("Print operacija ne int/char/bool izraza", singleStatement_print2);
	}
	
	@Override
	public void visit(ForNonterm forNonterm) {
		loopCnt++;
	}
	
	@Override
	public void visit(SingleStatement_for singleStatement_for) {
		loopCnt--;
	}
	
	@Override
	public void visit(SingleStatement_returnnone singleStatement_returnnone) {
		returnHappend = true;
		if(currentMethod.getType() != Tab.noType)
			report_error("nevalidan return iskaz unutar metode sa povratnim tipom: "+ currentMethod.getName(), singleStatement_returnnone);
	}
	
	@Override
	public void visit(SingleStatement_returnexpr singleStatement_returnexpr) {
		returnHappend = true;
		if(!currentMethod.getType().equals(singleStatement_returnexpr.getExpr().struct))
			report_error("Nekompatabilna povratna vrednost metode: " + currentMethod.getName(), singleStatement_returnexpr);
	}
	
	@Override
	public void visit(SingleStatement_break singleStatement_break) {
		if(loopCnt == 0)
			report_error("Break naredba se ne nalazi unutar tela For petlje.", singleStatement_break);
	}
	
	@Override
	public void visit(SingleStatement_continue singleStatement_continue) {
		if(loopCnt == 0)
			report_error("Continue naredba se ne nalazi unutar tela For petlje.", singleStatement_continue);
	}
	
	/* CONDITIONS */
	
	@Override
	public void visit(CondFact_single condFact_single) {
		if(!condFact_single.getArithmeticExpr().struct.equals(boolType)) {
			report_error("Logicki operand nije tipa bool.", condFact_single);
			condFact_single.struct = Tab.noType;
		}
		else {
			condFact_single.struct = boolType;
		}
	}
	
	@Override
	public void visit(CondFact_double condFact_double) {
		Struct left = condFact_double.getArithmeticExpr().struct;
		Struct right = condFact_double.getArithmeticExpr1().struct;
		if(left.compatibleWith(right)) {
			if(left.isRefType() || right.isRefType()) {
				if(condFact_double.getRelop() instanceof Relop_eq || condFact_double.getRelop() instanceof Relop_ne)
					condFact_double.struct = boolType;
				else {
					report_error("Poredjenje nizova sa ne adekvatnim relacionim operatorom.", condFact_double);
					condFact_double.struct = Tab.noType;
				}
			}
			else
				condFact_double.struct = boolType;
		}
		else {
			report_error("Logicki operandi nisu kompatibilni.", condFact_double);
			condFact_double.struct = Tab.noType;
		}
	}
	
	@Override
	public void visit(CondFactList_cf condFactList_cf) {
		condFactList_cf.struct = condFactList_cf.getCondFact().struct;
	}
	
	@Override
	public void visit(CondFactList_and condFactList_and) {
		Struct left = condFactList_and.getCondFactList().struct;
		Struct right = condFactList_and.getCondFact().struct;
		if(left.equals(boolType) && right.equals(boolType))
			condFactList_and.struct = boolType;
		else {
			report_error("And operacija ne bool vrednosti.", condFactList_and);
			condFactList_and.struct = Tab.noType;
		}
	}
	
	@Override
	public void visit(CondTerm condTerm) {
		condTerm.struct = condTerm.getCondFactList().struct;
	}
	
	@Override
	public void visit(CondTermList_ct condTermList_ct) {
		condTermList_ct.struct = condTermList_ct.getCondTerm().struct;
	}
	
	@Override
	public void visit(CondTermList_or condTermList_or) {
		Struct left = condTermList_or.getCondTermList().struct;
		Struct right = condTermList_or.getCondTerm().struct;
		if(left.equals(boolType) && right.equals(boolType))
			condTermList_or.struct = boolType;
		else {
			report_error("Or operacija ne bool vrednosti.", condTermList_or);
			condTermList_or.struct = Tab.noType;
		}
	}
	
	@Override
	public void visit(Condition condition) {
		condition.struct = condition.getCondTermList().struct;
		if(!condition.struct.equals(boolType))
			report_error("Uslov nije tipa bool.", condition);
	}
	
	

}
