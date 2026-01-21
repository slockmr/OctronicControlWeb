// Configuración de Firebase
const firebaseConfig = {
    apiKey: "AIzaSyAl-7H5G7rqTqpeSFW7UphxMbJtX86JDeg",
    authDomain: "octroniccontrol.firebaseapp.com",
    databaseURL: "https://octroniccontrol-default-rtdb.firebaseio.com",
    projectId: "octroniccontrol",
    storageBucket: "octroniccontrol.firebasestorage.app",
    messagingSenderId: "734002558843",
    appId: "1:734002558843:web:fbf46b10e3c5bc5f21c6c3"
};

// Inicializar Firebase
firebase.initializeApp(firebaseConfig);

// Referencias globales
const auth = firebase.auth();
const db = firebase.firestore();
const rtdb = firebase.database();

// Usuario actual
let currentUser = null;
let currentUserData = null;
