import React,{useEffect,useState} from "react";
import {Alert,SafeAreaView,View} from "react-native";
import AsyncStorage from "@react-native-async-storage/async-storage";
import {StatusBar} from "expo-status-bar";
import ReferenceBankingUI from "./ReferenceBankingUI";

const API=process.env.EXPO_PUBLIC_API_BASE_URL||"http://10.0.2.2:8090";
async function api(path:string,init:RequestInit={},token?:string){const headers=new Headers(init.headers);headers.set("Content-Type","application/json");if(token)headers.set("Authorization","Bearer "+token);const r=await fetch(API+path,{...init,headers});const raw=await r.text();let b:any={};try{b=raw?JSON.parse(raw):{}}catch{}if(!r.ok)throw new Error(b.error||b.message||"Request failed ("+r.status+")");return b}
const key=()=> "mobile-"+Date.now()+"-"+Math.random().toString(36).slice(2,12);
type Auth={token:string;userNumber:string};type Wallet={walletNumber:string;currencyCode:string;ledgerBalance:number;availableBalance:number;status:string};type Entry={transactionNumber:string;transactionType:string;status:string;direction:string;amount:number;currencyCode:string;reference:string;description:string;createdAt:string};type Statement={currencyCode:string;ledgerBalance:number;availableBalance:number;entries:Entry[];hasNext:boolean};

export default function App(){
 const [auth,setAuth]=useState<Auth|null>(null);const [wallet,setWallet]=useState<Wallet|null>(null);const [entries,setEntries]=useState<Entry[]>([]);const [loading,setLoading]=useState(true);
 useEffect(()=>{AsyncStorage.getItem("epay.auth").then(v=>{if(v)setAuth(JSON.parse(v));setLoading(false)})},[]);
 useEffect(()=>{if(auth)refresh(auth.token)},[auth]);
 async function refresh(token=auth?.token){if(!token)return;try{const [w,s]=await Promise.all([api("/api/v1/wallets/me",{},token),api("/api/v1/wallets/me/statement",{},token)]);setWallet(w);setEntries((s as Statement).entries||[])}catch(e:any){Alert.alert("e-Pay",e.message)}}
 if(loading)return <SafeAreaView style={{flex:1}}><View/></SafeAreaView>;
 if(!auth)return <SafeAreaView style={{flex:1,backgroundColor:"#F1F5F9"}}><StatusBar style="dark"/><View style={{flex:1,justifyContent:"center",alignItems:"center"}}><ReferenceBankingUI wallet={null} entries={[]} onSend={()=>Alert.alert("Sign in required","Sign in to use e-Pay.")} onFund={()=>Alert.alert("Sign in required","Sign in to use e-Pay.")} onTransactions={()=>{}} onMore={()=>{}}/></View></SafeAreaView>;
 return <SafeAreaView style={{flex:1,backgroundColor:"#F1F5F9"}}><StatusBar style="dark"/><ReferenceBankingUI wallet={wallet} entries={entries} onSend={()=>Alert.alert("Send","Use the send flow from the Pay button.")} onFund={()=>Alert.alert("Add Funds","Sandbox funding is available from the wallet actions.")} onTransactions={()=>{}} onMore={()=>{}}/></SafeAreaView>;
}
