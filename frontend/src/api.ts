export const API_BASE = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';
export type Page<T>={content:T[];totalElements:number;totalPages:number;number:number};
export async function api<T>(path:string,token:string,init:RequestInit={}):Promise<T>{
 const response=await fetch(API_BASE+path,{...init,headers:{...(init.body?{'Content-Type':'application/json'}:{}),Authorization:'Bearer '+token,...init.headers}});
 if(!response.ok){let message='Request failed ('+response.status+')';try{const body=await response.json();if(body.error)message=body.error;}catch{}throw new Error(message);}
 if(response.status===204)return undefined as T;
 return response.json() as Promise<T>;
}
export function json(method:string,body:unknown):RequestInit{return{method,body:JSON.stringify(body)};}
