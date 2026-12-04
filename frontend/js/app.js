/**
 * App UI Logic para Frontend Web GestoPago
 */

const CurpHelper = {
    ENTIDADES: {
        'AS': 'Aguascalientes', 'BC': 'Baja California', 'BS': 'Baja California Sur',
        'CC': 'Campeche', 'CL': 'Coahuila', 'CM': 'Colima', 'CS': 'Chiapas',
        'CH': 'Chihuahua', 'DF': 'Ciudad de México', 'DG': 'Durango', 'GT': 'Guanajuato',
        'GR': 'Guerrero', 'HG': 'Hidalgo', 'JC': 'Jalisco', 'MC': 'Estado de México',
        'MN': 'Michoacán', 'MS': 'Morelos', 'NT': 'Nayarit', 'NL': 'Nuevo León',
        'OC': 'Oaxaca', 'PL': 'Puebla', 'QT': 'Querétaro', 'QR': 'Quintana Roo',
        'SP': 'San Luis Potosí', 'SL': 'Sinaloa', 'SR': 'Sonora', 'TC': 'Tabasco',
        'TS': 'Tamaulipas', 'TL': 'Tlaxcala', 'VZ': 'Veracruz', 'YN': 'Yucatán',
        'ZS': 'Zacatecas', 'NE': 'Nacido en el Extranjero'
    },

    validar(curp) {
        if (!curp || curp.length !== 18) return false;
        const regex = /^[A-Z][AEIOUX][A-Z]{2}\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])[HM](AS|BC|BS|CC|CL|CM|CS|CH|DF|DG|GT|GR|HG|JC|MC|MN|MS|NT|NL|OC|PL|QT|QR|SP|SL|SR|TC|TS|TL|VZ|YN|ZS|NE)[B-DF-HJ-NP-TV-Z]{3}[A-Z0-9]\d$/i;
        return regex.test(curp);
    },

    desglosar(curp) {
        if (!this.validar(curp)) return null;
        const c = curp.toUpperCase();
        const yyStr = c.substring(4, 6);
        const mmStr = c.substring(6, 8);
        const ddStr = c.substring(8, 10);
        const sexoChar = c.charAt(10);
        const entidadClave = c.substring(11, 13);
        const sigloChar = c.charAt(16);

        const yy = parseInt(yyStr, 10);
        let fullYear;
        if (/\d/.test(sigloChar)) {
            fullYear = 1900 + yy;
        } else if (/[A-Z]/i.test(sigloChar)) {
            fullYear = 2000 + yy;
        } else {
            fullYear = yy <= 26 ? (2000 + yy) : (1900 + yy);
        }

        const fechaNacimiento = `${fullYear}-${mmStr}-${ddStr}`;
        const sexo = (sexoChar === 'H') ? 'Masculino' : 'Femenino';
        const entidad = this.ENTIDADES[entidadClave] || 'Ciudad de México';
        const rfcBase = c.substring(0, 10);
        const homoclave = (c.length >= 18) ? c.substring(15, 18) : 'XXX';
        const rfcCompleto = rfcBase + homoclave;
        const nacionalidad = (entidadClave === 'NE') ? 'Extranjera' : 'Mexicana';

        const hoy = new Date();
        const cumple = new Date(fullYear, parseInt(mmStr, 10) - 1, parseInt(ddStr, 10));
        let edad = hoy.getFullYear() - cumple.getFullYear();
        const m = hoy.getMonth() - cumple.getMonth();
        if (m < 0 || (m === 0 && hoy.getDate() < cumple.getDate())) {
            edad--;
        }

        return {
            curp: c,
            fechaNacimiento,
            sexo,
            entidad,
            rfcBase,
            rfcCompleto,
            nacionalidad,
            edad,
            esMayorDeEdad: edad >= 18
        };
    }
};

const EmailDomainHelper = {
    DOMINIOS_RECONOCIDOS: new Set([
        'gmail.com', 'googlemail.com',
        'outlook.com', 'outlook.es',
        'hotmail.com', 'hotmail.es',
        'yahoo.com', 'yahoo.com.mx', 'yahoo.es',
        'icloud.com', 'me.com', 'mac.com',
        'live.com', 'live.com.mx',
        'msn.com',
        'proton.me', 'protonmail.com',
        'zoho.com',
        'aol.com',
        'gmx.com', 'gmx.es',
        'mail.com',
        'unam.mx', 'comunidad.unam.mx',
        'ipn.mx', 'alumno.ipn.mx',
        'itesm.mx', 'tec.mx',
        'uam.mx', 'uanl.mx', 'udg.mx', 'uv.mx',
        'ibero.mx', 'anahuac.mx', 'buap.mx',
        'gob.mx', 'sat.gob.mx', 'imss.gob.mx', 'profeco.gob.mx', 'cfe.mx', 'pemex.com',
        'banco.com', 'empresa.com', 'test.com', 'example.com'
    ]),

    TLDS_VALIDOS: new Set([
        'com', 'net', 'org', 'edu', 'gob', 'mil', 'mx', 'es', 'co', 'io', 'me', 'app', 'info', 'biz', 'tv', 'dev'
    ]),

    PATRON_TECLADO_AZAR: /(asdf|qwer|zxcv|hjkl|jklñ|poiu|mnbvc|1234|qazwsx|wsxedc)/i,

    validar(correo) {
        if (!correo || typeof correo !== 'string') return false;
        const email = correo.trim().toLowerCase();
        const atIndex = email.indexOf('@');
        const lastAtIndex = email.lastIndexOf('@');

        if (atIndex <= 0 || atIndex !== lastAtIndex || atIndex === email.length - 1) {
            return false;
        }

        const localPart = email.substring(0, atIndex);
        const domainPart = email.substring(atIndex + 1);

        if (!/^[a-zA-Z0-9_.-]+$/.test(localPart)) {
            return false;
        }

        if (this.DOMINIOS_RECONOCIDOS.has(domainPart)) {
            return true;
        }

        // 1. REGLA ESTRICTA: NO permitir números después del '@'
        if (/\d/.test(domainPart)) {
            return false;
        }

        if (!domainPart.includes('.')) {
            return false;
        }

        const parts = domainPart.split('.');
        if (parts.length < 2) {
            return false;
        }

        const tld = parts[parts.length - 1];
        if (!this.TLDS_VALIDOS.has(tld)) {
            return false;
        }

        if (parts.length >= 3) {
            const secondTld = parts[parts.length - 2];
            if (tld === 'mx' && !this.TLDS_VALIDOS.has(secondTld)) {
                return false;
            }
        }

        const domainName = parts[0];
        if (domainName.length < 3 || domainName.length > 30) {
            return false;
        }

        if (!/^[a-z]+(-[a-z]+)*$/.test(domainName)) {
            return false;
        }

        // Debe contener al menos una vocal para evitar letras al azar sin sentido
        if (!/[aeiou]/.test(domainName)) {
            return false;
        }

        // No permitir letras repetidas excesivas al azar (ej: aaaa, zzzz)
        if (/([a-z])\1{3,}/.test(domainName)) {
            return false;
        }

        // No permitir patrones de teclado al azar (qwerty, asdf, etc.)
        if (this.PATRON_TECLADO_AZAR.test(domainName)) {
            return false;
        }

        return true;
    },

    obtenerMensajeError(correo) {
        if (!correo || !correo.trim()) {
            return 'El correo electrónico es obligatorio.';
        }
        const email = correo.trim().toLowerCase();
        const atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex !== email.lastIndexOf('@')) {
            return 'El correo debe tener un formato válido con un "@".';
        }
        const domainPart = email.substring(atIndex + 1);
        if (!domainPart) {
            return 'Ingresa un dominio después del @.';
        }
        if (/\d/.test(domainPart)) {
            return 'No se permiten números después del @ en el dominio del correo.';
        }
        if (!domainPart.includes('.')) {
            return 'El dominio después del @ debe incluir una extensión válida (ej. .com, .mx).';
        }
        if (!/[aeiou]/.test(domainPart)) {
            return 'El dominio no es válido. No se permiten combinaciones de letras al azar sin vocales.';
        }
        return 'El dominio del correo no es válido. Utiliza un dominio reconocido (ej. @gmail.com, @outlook.com, @hotmail.com), no letras o números al azar.';
    }
};

const MexicoGeoCatalog = {
    estados: [
        "Aguascalientes", "Baja California", "Baja California Sur", "Campeche", "Chiapas",
        "Chihuahua", "Ciudad de México", "Coahuila", "Colima", "Durango",
        "Estado de México", "Guanajuato", "Guerrero", "Hidalgo", "Jalisco",
        "Michoacán", "Morelos", "Nayarit", "Nuevo León", "Oaxaca",
        "Puebla", "Querétaro", "Quintana Roo", "San Luis Potosí", "Sinaloa",
        "Sonora", "Tabasco", "Tamaulipas", "Tlaxcala", "Veracruz",
        "Yucatán", "Zacatecas"
    ],

    municipios: {
        "Aguascalientes": ["Aguascalientes", "Asientos", "Calvillo", "Cosío", "El Llano", "Jesús María", "Pabellón de Arteaga", "Rincón de Romos", "San Francisco de los Romo", "San José de Gracia", "Tepezalá"],
        "Baja California": ["Ensenada", "Mexicali", "Playas de Rosarito", "San Felipe", "San Quintín", "Tecate", "Tijuana"],
        "Baja California Sur": ["Comondú", "La Paz", "Loreto", "Los Cabos", "Mulegé"],
        "Campeche": ["Calakmul", "Calkiní", "Campeche", "Candelaria", "Carmen", "Champotón", "Dzitbalché", "Escárcega", "Hecelchakán", "Hopelchén", "Palizada", "Seybaplaya", "Tenabo"],
        "Chiapas": ["Chiapa de Corzo", "Cintalapa", "Comitán de Domínguez", "Ocosingo", "Palenque", "San Cristóbal de las Casas", "Tapachula", "Tonalá", "Tuxtla Gutiérrez", "Villaflores"],
        "Chihuahua": ["Camargo", "Chihuahua", "Cuauhtémoc", "Delicias", "Guachochi", "Hidalgo del Parral", "Jiménez", "Juárez", "Meoqui", "Nuevo Casas Grandes"],
        "Ciudad de México": ["Álvaro Obregón", "Azcapotzalco", "Benito Juárez", "Coyoacán", "Cuajimalpa de Morelos", "Cuauhtémoc", "Gustavo A. Madero", "Iztacalco", "Iztapalapa", "Magdalena Contreras", "Miguel Hidalgo", "Milpa Alta", "Tláhuac", "Tlalpan", "Venustiano Carranza", "Xochimilco"],
        "Coahuila": ["Acuña", "Frontera", "Matamoros", "Monclova", "Piedras Negras", "Ramos Arizpe", "Sabinas", "Saltillo", "San Pedro", "Torreón"],
        "Colima": ["Armería", "Colima", "Comala", "Coquimatlán", "Cuauhtémoc", "Ixtlahuacán", "Manzanillo", "Minatitlán", "Tecomán", "Villa de Álvarez"],
        "Durango": ["Canatlán", "Cuencamé", "Durango", "El Oro", "Gómez Palacio", "Lerdo", "Pueblo Nuevo", "Santiago Papasquiaro", "Vicente Guerrero"],
        "Estado de México": ["Almoloya de Juárez", "Atizapán de Zaragoza", "Atlacomulco", "Chalco", "Chicoloapan", "Chimalhuacán", "Coacalco de Berriozábal", "Cuautitlán", "Cuautitlán Izcalli", "Ecatepec de Morelos", "Huixquilucan", "Ixtapaluca", "La Paz", "Lerma", "Metepec", "Naucalpan de Juárez", "Nezahualcóyotl", "Nicolás Romero", "San Mateo Atenco", "Tecámac", "Tenancingo", "Texcoco", "Tlalnepantla de Baz", "Toluca", "Tultepec", "Tultitlán", "Valle de Bravo", "Valle de Chalco Solidaridad", "Zinacantepec", "Zumpango"],
        "Guanajuato": ["San Felipe", "Guanajuato", "León", "Irapuato", "Celaya", "San Miguel de Allende", "Dolores Hidalgo C.I.N.", "Salamanca", "Silao de la Victoria", "San Francisco del Rincón", "Purísima del Rincón", "Acámbaro", "Valle de Santiago", "Cortazar", "San Luis de la Paz", "Moroleón", "Uriangato", "Salvatierra", "Pénjamo", "Abasolo", "Apaseo el Grande", "Apaseo el Alto", "Comonfort", "San José Iturbide", "Yuriria", "Santa Cruz de Juventino Rosas", "Villagrán", "Jaral del Progreso", "Romita", "San Diego de la Unión", "Doctor Mora", "Jerécuaro", "Manuel Doblado", "Cuerámaro", "Huanímaro", "Pueblo Nuevo", "Tarimoro", "Ocampo", "Tarandacuao", "Coroneo", "Tierra Blanca", "Victoria", "Santa Catarina", "Atarjea", "Xichú"],
        "Guerrero": ["Acapulco de Juárez", "Chilapa de Álvarez", "Chilpancingo de los Bravo", "Coyuca de Benítez", "Iguala de la Independencia", "Taxco de Alarcón", "Tlapa de Comonfort", "Zihuatanejo de Azueta"],
        "Hidalgo": ["Actopan", "Huejutla de Reyes", "Ixmiquilpan", "Mineral de la Reforma", "Pachuca de Soto", "Tepeapulco", "Tepeji del Río de Ocampo", "Tizayuca", "Tula de Allende", "Tulancingo de Bravo"],
        "Jalisco": ["Ameca", "Arandas", "Autlán de Navarro", "Chapala", "Ciudad Guzmán (Zapotlán)", "El Salto", "Encarnación de Díaz", "Guadalajara", "La Barca", "Lagos de Moreno", "Ocotlán", "Puerto Vallarta", "San Juan de los Lagos", "San Pedro Tlaquepaque", "Tala", "Tepatitlán de Morelos", "Tlajomulco de Zúñiga", "Tonalá", "Zapopan"],
        "Michoacán": ["Apatzingán", "Hidalgo", "La Piedad", "Lázaro Cárdenas", "Maravatío", "Morelia", "Pátzcuaro", "Sahuayo", "Uruapan", "Zamora", "Zitácuaro"],
        "Morelos": ["Ayala", "Cuautla", "Cuernavaca", "Emiliano Zapata", "Jiutepec", "Jojutla", "Temixco", "Tepoztlán", "Xochitepec", "Yautepec", "Zacatepec"],
        "Nayarit": ["Acaponeta", "Bahía de Banderas", "Compostela", "Ixtlán del Río", "San Blas", "Santiago Ixcuintla", "Tecuala", "Tepic", "Tuxpan", "Xalisco"],
        "Nuevo León": ["Apodaca", "Cadereyta Jiménez", "García", "General Escobedo", "Guadalupe", "Juárez", "Linares", "Montemorelos", "Monterrey", "Pesquería", "Salinas Victoria", "San Nicolás de los Garza", "San Pedro Garza García", "Santa Catarina", "Santiago"],
        "Oaxaca": ["Huajuapan de León", "Juchitán de Zaragoza", "Oaxaca de Juárez", "Salina Cruz", "San Juan Bautista Tuxtepec", "San Pedro Mixtepec", "Santa Cruz Xoxocotlán", "Santa Lucía del Camino", "Santo Domingo Tehuantepec"],
        "Puebla": ["Amozoc", "Atlixco", "Chignahuapan", "Cuautlancingo", "Huauchinango", "Izúcar de Matamoros", "Puebla", "San Andrés Cholula", "San Martín Texmelucan", "San Pedro Cholula", "Tehuacán", "Tepeaca", "Teziutlán", "Zacatlán"],
        "Querétaro": ["Amealco de Bonfil", "Cadereyta de Montes", "Colón", "Corregidora", "El Marqués", "Ezequiel Montes", "Huimilpan", "Jalpan de Serra", "Pedro Escobedo", "Querétaro", "San Juan del Río", "Tequisquiapan", "Tolimán"],
        "Quintana Roo": ["Bacalar", "Benito Juárez (Cancún)", "Cozumel", "Felipe Carrillo Puerto", "Isla Mujeres", "José María Morelos", "Lázaro Cárdenas", "Othón P. Blanco (Chetumal)", "Puerto Morelos", "Solidaridad (Playa del Carmen)", "Tulum"],
        "San Luis Potosí": ["Cerritos", "Ciudad Valles", "Matehuala", "Rioverde", "San Luis Potosí", "Soledad de Graciano Sánchez", "Tamazunchale", "Villa de Reyes"],
        "Sinaloa": ["Ahome (Los Mochis)", "Culiacán", "El Fuerte", "Escuinapa", "Guasave", "Mazatlán", "Navolato", "Salvador Alvarado (Guamúchil)"],
        "Sonora": ["Agua Prieta", "Caborca", "Cajeme (Ciudad Obregón)", "Empalme", "Guaymas", "Hermosillo", "Navojoa", "Nogales", "Puerto Peñasco", "San Luis Río Colorado"],
        "Tabasco": ["Cárdenas", "Centro (Villahermosa)", "Comalcalco", "Cunduacán", "Huimanguillo", "Macuspana", "Paraíso", "Teapa", "Tenosique"],
        "Tamaulipas": ["Altamira", "Ciudad Madero", "Ciudad Victoria", "El Mante", "Matamoros", "Nuevo Laredo", "Reynosa", "Río Bravo", "Tampico", "Valle Hermoso"],
        "Tlaxcala": ["Apizaco", "Calpulalpan", "Chiautempan", "Contla de Juan Cuamatzi", "Huamantla", "San Pablo del Monte", "Tlaxcala", "Zacatelco"],
        "Veracruz": ["Alvarado", "Boca del Río", "Coatzacoalcos", "Córdoba", "Cosoleacaque", "Fortín", "Martínez de la Torre", "Medellín de Bravo", "Minatitlán", "Orizaba", "Papantla", "Poza Rica de Hidalgo", "San Andrés Tuxtla", "Tuxpan", "Veracruz", "Xalapa"],
        "Yucatán": ["Hunucmá", "Izamal", "Kanasín", "Mérida", "Motul", "Oxkutzcab", "Progreso", "Tekax", "Ticul", "Tizimín", "Umán", "Valladolid"],
        "Zacatecas": ["Calera", "Fresnillo", "Guadalupe", "Jerez", "Loreto", "Ojocaliente", "Río Grande", "Sombrerete", "Tlaltenango de Sánchez Román", "Zacatecas"]
    },

    coloniasPorMunicipio: {
        "San Felipe": ["San Felipe Centro", "Benito Juárez", "El Tepeyac", "La Florida", "Los Arcos", "San Antonio", "Plazuela de San Felipe", "La Esperanza", "Independencia"],
        "Guanajuato": ["Guanajuato Centro", "Marfil", "Pozuelos", "Pueblito de Rocha", "Noria Alta", "Paseo de la Presa", "Pastita", "Yerbabuena", "San Javier"],
        "León": ["León Centro", "San Juan de Dios", "Arbide", "Campestre", "Andrade", "León Moderno", "Jardines del Moral", "Valle del Campestre", "San Jerónimo", "Delta"],
        "Irapuato": ["Irapuato Centro", "La Moderna", "Villas de Irapuato", "San Roque", "Las Heras", "Plan Guanajuato", "Los Reyes"],
        "Celaya": ["Celaya Centro", "Alameda", "Las Fuentes", "Residencial Celaya", "Campestre", "Fovissste", "Los Olivos"],
        "San Miguel de Allende": ["San Miguel de Allende Centro", "San Antonio", "Guadalupe", "Independencia", "La Aurora", "Atascadero", "Ojo de Agua"],
        "Dolores Hidalgo C.I.N.": ["Dolores Hidalgo Centro", "Lindavista", "La Cieneguita", "Mariano Balleza", "San Cristóbal", "La Alameda"],
        "Salamanca": ["Salamanca Centro", "Bellavista", "San Pedro", "Las Reynas", "Villas del Valle", "San Roque"],
        "Silao de la Victoria": ["Silao Centro", "La Joyita", "Sopeña", "Valle de San José", "Los Ángeles"],
        "San Francisco del Rincón": ["San Francisco Centro", "Cuauhtémoc", "El Carmen", "San Miguel", "Purísima"],
        "Cuauhtémoc": ["Centro", "Juárez", "Roma Norte", "Roma Sur", "Condesa", "Hipódromo Condesa", "San Rafael", "Santa María la Ribera", "Doctores", "Obrera"],
        "Benito Juárez": ["Del Valle Centro", "Del Valle Sur", "Del Valle Norte", "Nápoles", "Narvarte Poniente", "Narvarte Oriente", "Insurgentes Mixcoac", "Portales Norte", "Portales Sur"],
        "Álvaro Obregón": ["San Ángel", "Campestre", "Florida", "Guadalupe Inn", "Las Águilas", "Santa Fe"],
        "Coyoacán": ["Del Carmen", "Villa Coyoacán", "Campestre Coyoacán", "Santa Catarina", "Copilco Universidad", "Paseos de Taxqueña"],
        "Miguel Hidalgo": ["Polanco I Sección", "Polanco II Sección", "Polanco III Sección", "Lomas de Chapultepec", "Anzures", "San Miguel Chapultepec", "Escandón"],
        "Monterrey": ["Monterrey Centro", "Mirador", "Obispado", "San Jerónimo", "Mitras Centro", "Cumbres 1er Sector", "Contry"],
        "San Pedro Garza García": ["Del Valle", "Valle Oriente", "Fuentes del Valle", "Colinas de San Agustín", "Zona Valle"],
        "Guadalajara": ["Guadalajara Centro", "Americana", "Ladrón de Guevara", "Providencia 1a Sección", "Mexicaltzingo", "Moderna", "Chapultepec"],
        "Zapopan": ["Puerta de Hierro", "Colinas de San Javier", "Ciudad Granja", "Las Águilas", "La Calma", "Residencial Victoria", "Paseos del Sol"],
        "Puebla": ["Puebla Centro", "El Carmen", "La Paz", "Belisario Domínguez", "Anzures", "Gabriel Pastor", "San Manuel"],
        "San Andrés Cholula": ["Angelópolis", "San Bernardino", "Tlaxcalancingo", "La Vista Country Club", "Residencial Sonata"],
        "Querétaro": ["Querétaro Centro", "Juriquilla", "Santa Rosa Jáuregui", "Álamos 1a Sección", "Cimatario", "Carretas", "Milenio III"],
        "Mérida": ["Mérida Centro", "Santa Ana", "Altabrisa", "Montebello", "García Ginerés", "Itzimná", "Campestre"]
    },

    obtenerColonias(municipio) {
        if (!municipio) return [];
        if (this.coloniasPorMunicipio[municipio]) {
            return this.coloniasPorMunicipio[municipio];
        }
        return [`${municipio} Centro`, 'Residencial', 'San Antonio', 'Jardines', 'Benito Juárez', 'La Paz', 'El Bosque', 'Industrial'];
    }
};

const PostalCatalog = {
    DATA: {
        // CDMX
        '06000': { estado: 'Ciudad de México', municipio: 'Cuauhtémoc', colonias: ['Centro', 'Alameda', 'Barrio Chino'] },
        '06600': { estado: 'Ciudad de México', municipio: 'Cuauhtémoc', colonias: ['Juárez', 'Zona Rosa'] },
        '06700': { estado: 'Ciudad de México', municipio: 'Cuauhtémoc', colonias: ['Roma Norte', 'La Romita'] },
        '06760': { estado: 'Ciudad de México', municipio: 'Cuauhtémoc', colonias: ['Roma Sur'] },
        '06100': { estado: 'Ciudad de México', municipio: 'Cuauhtémoc', colonias: ['Hipódromo Condesa', 'Condesa'] },
        '06140': { estado: 'Ciudad de México', municipio: 'Cuauhtémoc', colonias: ['Condesa', 'Hipódromo'] },
        '03100': { estado: 'Ciudad de México', municipio: 'Benito Juárez', colonias: ['Del Valle Centro', 'Insurgentes San Borja'] },
        '03104': { estado: 'Ciudad de México', municipio: 'Benito Juárez', colonias: ['Del Valle Sur'] },
        '03810': { estado: 'Ciudad de México', municipio: 'Benito Juárez', colonias: ['Nápoles', 'Ampliación Nápoles'] },
        '01000': { estado: 'Ciudad de México', municipio: 'Álvaro Obregón', colonias: ['San Ángel', 'Campestre'] },
        '04000': { estado: 'Ciudad de México', municipio: 'Coyoacán', colonias: ['Del Carmen', 'Villa Coyoacán'] },
        '11000': { estado: 'Ciudad de México', municipio: 'Miguel Hidalgo', colonias: ['Lomas de Chapultepec', 'Molino del Rey'] },
        '11560': { estado: 'Ciudad de México', municipio: 'Miguel Hidalgo', colonias: ['Polanco I Sección', 'Polanco II Sección'] },
        '14000': { estado: 'Ciudad de México', municipio: 'Tlalpan', colonias: ['Tlalpan Centro', 'La Joya'] },
        '07000': { estado: 'Ciudad de México', municipio: 'Gustavo A. Madero', colonias: ['Villa Gustavo A. Madero', 'Tepeyac Insurgentes'] },
        '09000': { estado: 'Ciudad de México', municipio: 'Iztapalapa', colonias: ['San Lucas', 'San Pedro'] },
        // Estado de México
        '50000': { estado: 'Estado de México', municipio: 'Toluca', colonias: ['Toluca Centro', 'San Sebastián'] },
        '52140': { estado: 'Estado de México', municipio: 'Metepec', colonias: ['Metepec Centro', 'La Providencia'] },
        '53000': { estado: 'Estado de México', municipio: 'Naucalpan de Juárez', colonias: ['Naucalpan Centro', 'San Bartolo'] },
        '53100': { estado: 'Estado de México', municipio: 'Naucalpan de Juárez', colonias: ['Ciudad Satélite', 'La Florida'] },
        '54000': { estado: 'Estado de México', municipio: 'Tlalnepantla de Baz', colonias: ['Tlalnepantla Centro', 'San Javier'] },
        '52760': { estado: 'Estado de México', municipio: 'Huixquilucan', colonias: ['Interlomas', 'Lomas Anáhuac'] },
        '57000': { estado: 'Estado de México', municipio: 'Nezahualcóyotl', colonias: ['Juárez Pantitlán', 'Las Palmas'] },
        '55000': { estado: 'Estado de México', municipio: 'Ecatepec de Morelos', colonias: ['San Cristóbal Centro', 'La Mora'] },
        // Nuevo León
        '64000': { estado: 'Nuevo León', municipio: 'Monterrey', colonias: ['Monterrey Centro', 'Mirador', 'Obispado'] },
        '66220': { estado: 'Nuevo León', municipio: 'San Pedro Garza García', colonias: ['Del Valle', 'Valle Oriente'] },
        '66450': { estado: 'Nuevo León', municipio: 'San Nicolás de los Garza', colonias: ['San Nicolás Centro', 'Anáhuac'] },
        '67100': { estado: 'Nuevo León', municipio: 'Guadalupe', colonias: ['Guadalupe Centro', 'Contry'] },
        // Jalisco
        '44100': { estado: 'Jalisco', municipio: 'Guadalajara', colonias: ['Guadalajara Centro', 'Mexicaltzingo'] },
        '44600': { estado: 'Jalisco', municipio: 'Guadalajara', colonias: ['Providencia 1a Sección', 'Ladrón de Guevara'] },
        '45050': { estado: 'Jalisco', municipio: 'Zapopan', colonias: ['Las Águilas', 'La Calma'] },
        '45110': { estado: 'Jalisco', municipio: 'Zapopan', colonias: ['Puerta de Hierro', 'Colinas de San Javier'] },
        '45500': { estado: 'Jalisco', municipio: 'San Pedro Tlaquepaque', colonias: ['Tlaquepaque Centro', 'El Vergel'] },
        // Puebla
        '72000': { estado: 'Puebla', municipio: 'Puebla', colonias: ['Puebla Centro', 'El Carmen'] },
        '72160': { estado: 'Puebla', municipio: 'Puebla', colonias: ['La Paz', 'Belisario Domínguez'] },
        '72810': { estado: 'Puebla', municipio: 'San Andrés Cholula', colonias: ['Angelópolis', 'San Bernardino'] },
        // Querétaro
        '76000': { estado: 'Querétaro', municipio: 'Querétaro', colonias: ['Querétaro Centro', 'El Marqués'] },
        '76160': { estado: 'Querétaro', municipio: 'Querétaro', colonias: ['Juriquilla', 'Santa Rosa Jáuregui'] },
        '76900': { estado: 'Querétaro', municipio: 'Corregidora', colonias: ['El Pueblito', 'Candiles'] },
        // Guanajuato
        '37600': { estado: 'Guanajuato', municipio: 'San Felipe', colonias: ['San Felipe Centro', 'Benito Juárez', 'El Tepeyac', 'La Florida', 'Los Arcos', 'San Antonio', 'Plazuela de San Felipe', 'La Esperanza'] },
        '37000': { estado: 'Guanajuato', municipio: 'León', colonias: ['León Centro', 'San Juan de Dios', 'Arbide', 'Campestre'] },
        '36000': { estado: 'Guanajuato', municipio: 'Guanajuato', colonias: ['Guanajuato Centro', 'Marfil', 'Pozuelos', 'Pueblito de Rocha'] },
        '36500': { estado: 'Guanajuato', municipio: 'Irapuato', colonias: ['Irapuato Centro', 'La Moderna', 'Villas de Irapuato'] },
        '37700': { estado: 'Guanajuato', municipio: 'San Miguel de Allende', colonias: ['San Miguel de Allende Centro', 'San Antonio', 'Guadalupe', 'Independencia'] },
        '37800': { estado: 'Guanajuato', municipio: 'Dolores Hidalgo C.I.N.', colonias: ['Dolores Hidalgo Centro', 'Lindavista', 'La Cieneguita', 'Mariano Balleza'] },
        '38000': { estado: 'Guanajuato', municipio: 'Celaya', colonias: ['Celaya Centro', 'Alameda', 'Las Fuentes', 'Residencial Celaya'] },
        '36700': { estado: 'Guanajuato', municipio: 'Salamanca', colonias: ['Salamanca Centro', 'Bellavista', 'San Pedro', 'Las Reynas'] },
        '36250': { estado: 'Guanajuato', municipio: 'Silao de la Victoria', colonias: ['Silao Centro', 'La Joyita', 'Sopeña'] },
        '36300': { estado: 'Guanajuato', municipio: 'San Francisco del Rincón', colonias: ['San Francisco Centro', 'Cuauhtémoc', 'El Carmen'] },
        '38300': { estado: 'Guanajuato', municipio: 'Cortazar', colonias: ['Cortazar Centro', 'Paseo del Ángel'] },
        '38600': { estado: 'Guanajuato', municipio: 'Acámbaro', colonias: ['Acámbaro Centro', 'San Isidro'] },
        '38800': { estado: 'Guanajuato', municipio: 'Moroleón', colonias: ['Moroleón Centro', 'El Progreso'] },
        '38900': { estado: 'Guanajuato', municipio: 'Salvatierra', colonias: ['Salvatierra Centro', 'San Juan'] },
        '37900': { estado: 'Guanajuato', municipio: 'San Luis de la Paz', colonias: ['San Luis de la Paz Centro', 'La Central'] },
        // Veracruz
        '91700': { estado: 'Veracruz', municipio: 'Veracruz', colonias: ['Veracruz Centro', 'Faros'] },
        '91000': { estado: 'Veracruz', municipio: 'Xalapa', colonias: ['Xalapa Centro', 'Coatepec'] },
        '94294': { estado: 'Veracruz', municipio: 'Boca del Río', colonias: ['Costa de Oro', 'Mocambo'] },
        // Yucatán
        '97000': { estado: 'Yucatán', municipio: 'Mérida', colonias: ['Mérida Centro', 'Santa Ana'] },
        '97115': { estado: 'Yucatán', municipio: 'Mérida', colonias: ['Altabrisa', 'Montebello'] },
        // Quintana Roo
        '77500': { estado: 'Quintana Roo', municipio: 'Benito Juárez (Cancún)', colonias: ['Cancún Centro', 'Puerto Juárez'] },
        '77710': { estado: 'Quintana Roo', municipio: 'Solidaridad (Playa del Carmen)', colonias: ['Playa del Carmen Centro', 'Playacar'] },
        // Morelos
        '62000': { estado: 'Morelos', municipio: 'Cuernavaca', colonias: ['Cuernavaca Centro', 'Acapantzingo'] },
        // Coahuila
        '25000': { estado: 'Coahuila', municipio: 'Saltillo', colonias: ['Saltillo Centro', 'República'] },
        '27000': { estado: 'Coahuila', municipio: 'Torreón', colonias: ['Torreón Centro', 'Campestre'] },
        // San Luis Potosí
        '78000': { estado: 'San Luis Potosí', municipio: 'San Luis Potosí', colonias: ['San Luis Potosí Centro', 'Tequisquiapan'] },
        // Chihuahua
        '31000': { estado: 'Chihuahua', municipio: 'Chihuahua', colonias: ['Chihuahua Centro', 'San Felipe'] },
        '32000': { estado: 'Chihuahua', municipio: 'Juárez', colonias: ['Ciudad Juárez Centro', 'El Chamizal'] },
        // Sonora
        '83000': { estado: 'Sonora', municipio: 'Hermosillo', colonias: ['Hermosillo Centro', 'Pitic'] },
        // Baja California
        '22000': { estado: 'Baja California', municipio: 'Tijuana', colonias: ['Tijuana Centro', 'Zona Río'] },
        '21000': { estado: 'Baja California', municipio: 'Mexicali', colonias: ['Mexicali Centro', 'Nueva'] },
        // Aguascalientes
        '20000': { estado: 'Aguascalientes', municipio: 'Aguascalientes', colonias: ['Aguascalientes Centro', 'San Marcos'] }
    },

    buscar(cp) {
        if (!cp || cp.length !== 5) return null;
        if (this.DATA[cp]) return this.DATA[cp];
        
        const numCp = parseInt(cp, 10);
        const prefijo = cp.substring(0, 2);

        // Mapeo detallado para Guanajuato (CPs 36000 a 38999)
        if (prefijo === '37') {
            let mun = 'León';
            if (numCp >= 37600 && numCp <= 37699) mun = 'San Felipe';
            else if (numCp >= 37700 && numCp <= 37799) mun = 'San Miguel de Allende';
            else if (numCp >= 37800 && numCp <= 37899) mun = 'Dolores Hidalgo C.I.N.';
            else if (numCp >= 37900 && numCp <= 37999) mun = 'San Luis de la Paz';
            return {
                estado: 'Guanajuato',
                municipio: mun,
                colonias: MexicoGeoCatalog.obtenerColonias(mun)
            };
        }
        if (prefijo === '36') {
            let mun = 'Guanajuato';
            if (numCp >= 36500 && numCp <= 36699) mun = 'Irapuato';
            else if (numCp >= 36700 && numCp <= 36999) mun = 'Salamanca';
            else if (numCp >= 36250 && numCp <= 36299) mun = 'Silao de la Victoria';
            return {
                estado: 'Guanajuato',
                municipio: mun,
                colonias: MexicoGeoCatalog.obtenerColonias(mun)
            };
        }
        if (prefijo === '38') {
            let mun = 'Celaya';
            if (numCp >= 38300 && numCp <= 38599) mun = 'Cortazar';
            else if (numCp >= 38600 && numCp <= 38799) mun = 'Acámbaro';
            else if (numCp >= 38800 && numCp <= 38899) mun = 'Moroleón';
            else if (numCp >= 38900 && numCp <= 38999) mun = 'Salvatierra';
            return {
                estado: 'Guanajuato',
                municipio: mun,
                colonias: MexicoGeoCatalog.obtenerColonias(mun)
            };
        }

        const mapEstados = {
            '01': 'Ciudad de México', '02': 'Ciudad de México', '03': 'Ciudad de México', '04': 'Ciudad de México',
            '05': 'Ciudad de México', '06': 'Ciudad de México', '07': 'Ciudad de México', '08': 'Ciudad de México',
            '09': 'Ciudad de México', '10': 'Ciudad de México', '11': 'Ciudad de México', '12': 'Ciudad de México',
            '13': 'Ciudad de México', '14': 'Ciudad de México', '15': 'Ciudad de México', '16': 'Ciudad de México',
            '50': 'Estado de México', '51': 'Estado de México', '52': 'Estado de México', '53': 'Estado de México',
            '54': 'Estado de México', '55': 'Estado de México', '56': 'Estado de México', '57': 'Estado de México',
            '64': 'Nuevo León', '65': 'Nuevo León', '66': 'Nuevo León', '67': 'Nuevo León',
            '44': 'Jalisco', '45': 'Jalisco', '46': 'Jalisco', '47': 'Jalisco', '48': 'Jalisco', '49': 'Jalisco',
            '72': 'Puebla', '73': 'Puebla', '74': 'Puebla', '75': 'Puebla',
            '76': 'Querétaro',
            '91': 'Veracruz', '92': 'Veracruz', '93': 'Veracruz', '94': 'Veracruz',
            '97': 'Yucatán', '77': 'Quintana Roo', '62': 'Morelos', '25': 'Coahuila',
            '78': 'San Luis Potosí', '31': 'Chihuahua', '32': 'Chihuahua', '83': 'Sonora',
            '21': 'Baja California', '22': 'Baja California', '20': 'Aguascalientes', '80': 'Sinaloa',
            '58': 'Michoacán', '87': 'Tamaulipas', '88': 'Tamaulipas', '89': 'Tamaulipas'
        };
        const estado = mapEstados[prefijo];
        if (estado) {
            const munDefault = MexicoGeoCatalog.municipios[estado] ? MexicoGeoCatalog.municipios[estado][0] : 'Centro';
            return {
                estado,
                municipio: munDefault,
                colonias: MexicoGeoCatalog.obtenerColonias(munDefault)
            };
        }
        return null;
    }
};

const AppUI = {
    catalogItems: [],
    selectedItem: null,
    isReferenceValid: false,
    currentAccount: '4000123456789012',
    currentWizardStep: 1,

    init() {
        const loginEmail = document.getElementById('login-email');
        const loginPass = document.getElementById('login-password');
        if (loginEmail) loginEmail.value = '';
        if (loginPass) loginPass.value = '';

        this.updateServerLabel();
        AuthManager.init();
        this.poblarEstados();
        this.bindEvents();
        this.initMobileKeyboardHandling();
    },

    initMobileKeyboardHandling() {
        if (this._keyboardHandlingBound) return;
        this._keyboardHandlingBound = true;

        const baseHeight = window.innerHeight || document.documentElement.clientHeight || 0;
        const syncViewport = () => {
            const vv = window.visualViewport;
            const visibleHeight = vv ? vv.height : window.innerHeight;
            document.documentElement.style.setProperty('--vvh', `${Math.round(visibleHeight)}px`);
            const keyboardOpen = baseHeight > 0 && (baseHeight - visibleHeight) > 120;
            document.body.classList.toggle('keyboard-open', keyboardOpen);
        };

        if (window.visualViewport) {
            window.visualViewport.addEventListener('resize', syncViewport);
            window.visualViewport.addEventListener('scroll', syncViewport);
        }
        window.addEventListener('resize', syncViewport);
        syncViewport();

        document.addEventListener('focusin', (e) => {
            const el = e.target;
            if (!el || !el.matches || !el.matches('input, textarea, select')) return;
            setTimeout(() => {
                syncViewport();
                try {
                    el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
                } catch (_) {
                    el.scrollIntoView();
                }
            }, 260);
        });

        document.addEventListener('focusout', () => {
            setTimeout(syncViewport, 180);
        });
    },

    updateServerLabel() {
        const label = document.getElementById('active-server-label');
        if (label && window.ApiConfig) {
            label.innerText = ApiConfig.getBaseUrl();
        }
    },

    openServerConfigModal() {
        const modal = document.getElementById('modal-server-config');
        const input = document.getElementById('server-config-url');
        if (input && window.ApiConfig) {
            input.value = ApiConfig.getBaseUrl();
        }
        if (modal) modal.classList.remove('hidden');
    },

    closeServerConfigModal() {
        document.getElementById('modal-server-config')?.classList.add('hidden');
    },

    applyServerPreset(url) {
        const input = document.getElementById('server-config-url');
        if (input) input.value = url;
    },

    saveServerConfig() {
        const input = document.getElementById('server-config-url');
        const url = input ? input.value.trim() : '';
        if (!url || !/^https?:\/\/.+/i.test(url)) {
            this.showToast('Ingresa una URL válida (http:// o https://)', 'error');
            return;
        }
        ApiConfig.setBaseUrl(url);
        this.updateServerLabel();
        this.closeServerConfigModal();
        this.showToast(`Servidor actualizado: ${ApiConfig.getBaseUrl()}`, 'success');
    },

    _renderQrEnContenedor(container, otpUri, totpQrUrl) {
        if (!container) return;
        container.innerHTML = '';
        if (typeof QRCode !== 'undefined' && otpUri) {
            const tmp = document.createElement('div');
            const qrGen = new QRCode(tmp, { text: otpUri, width: 184, height: 184, correctLevel: QRCode.CorrectLevel.L });
            const model = qrGen._oQRCode;
            if (model) {
                const count = model.getModuleCount();
                const quiet = 4;
                const scale = Math.max(4, Math.floor(184 / (count + quiet * 2)));
                const size = (count + quiet * 2) * scale;
                const canvas = document.createElement('canvas');
                canvas.width = size;
                canvas.height = size;
                canvas.style.width = size + 'px';
                canvas.style.height = size + 'px';
                canvas.style.imageRendering = 'pixelated';
                canvas.className = 'rounded-xl border border-purple-200/80 shadow-sm bg-white';
                const ctx = canvas.getContext('2d');
                ctx.imageSmoothingEnabled = false;
                ctx.fillStyle = '#ffffff';
                ctx.fillRect(0, 0, size, size);
                ctx.fillStyle = '#000000';
                for (let r = 0; r < count; r++) {
                    for (let c = 0; c < count; c++) {
                        if (model.isDark(r, c)) {
                            ctx.fillRect((c + quiet) * scale, (r + quiet) * scale, scale, scale);
                        }
                    }
                }
                container.appendChild(canvas);
                return;
            }
            container.appendChild(tmp);
            return;
        }
        if (totpQrUrl) {
            const img = document.createElement('img');
            img.src = totpQrUrl;
            img.alt = 'QR Google Authenticator';
            img.className = 'w-44 h-44 rounded-xl border border-purple-200 p-1 bg-white shadow-sm';
            container.appendChild(img);
        }
    },

    solicitarCodigoVerificacion(correoDestino, titulo, opciones = {}) {
        const opts = (typeof opciones === 'object' && opciones !== null)
            ? opciones
            : { paso: opciones ? 'GOOGLE_AUTH' : 'CORREO' };
        const esGoogleAuth = opts.paso === 'GOOGLE_AUTH';
        const badge = opts.badge || (esGoogleAuth ? 'Paso 2 de 2 · Google Authenticator' : 'Verificación por Correo');
        const icono = esGoogleAuth ? '🛡️' : '✉️';
        const subtituloHeader = opts.subtituloHeader || (esGoogleAuth ? 'Doble Factor (2FA)' : 'Seguridad GestoPago');
        const textoBoton = opts.textoBoton || (esGoogleAuth ? 'Confirmar Acceso ✦' : 'Verificar Código ✦');
        const labelInput = esGoogleAuth ? 'Token dinámico de 6 dígitos (Google Authenticator)' : 'Código de 6 dígitos enviado a tu correo';
        const mensaje = opts.mensaje || (esGoogleAuth
            ? 'Abre tu app Google Authenticator e ingresa el código dinámico de 6 dígitos de tu cuenta BancoIntegrador.'
            : `Se envió una notificación con tu código de 6 dígitos a ${correoDestino || 'tu correo registrado'}.`);
        const totpInfo = opts.totpInfo || null;
        const mostrarTotpInicial = !!opts.mostrarTotpInicial;
        const errorMensaje = opts.errorMensaje || '';

        return new Promise(resolve => {
            const overlay = document.createElement('div');
            overlay.className = 'fixed inset-0 bg-slate-900/50 backdrop-blur-md z-[100] flex items-center justify-center p-4 overflow-y-auto';
            overlay.innerHTML = `
                <form class="y2k-glass w-full max-w-md my-auto overflow-hidden border border-white/90 shadow-2xl bg-white/95 animate-cute-pop rounded-3xl">
                    <div class="p-5 bg-gradient-to-r from-violet-600 via-purple-600 to-fuchsia-600 text-white flex items-center justify-between gap-3">
                        <div class="flex items-center gap-3 min-w-0">
                            <div class="w-11 h-11 rounded-2xl bg-white/20 backdrop-blur-sm border border-white/30 flex items-center justify-center text-xl shrink-0 shadow-inner">${icono}</div>
                            <div class="min-w-0">
                                <h2 class="auth-v-title font-syne font-black text-base sm:text-lg leading-tight truncate"></h2>
                                <p class="auth-v-subtitle text-xs text-purple-100 font-jakarta truncate"></p>
                            </div>
                        </div>
                        <button type="button" class="auth-verification-cancel w-8 h-8 rounded-full bg-white/20 hover:bg-white/30 text-white font-bold flex items-center justify-center transition cursor-pointer shrink-0">&times;</button>
                    </div>
                    <div class="p-5 sm:p-6 space-y-4 max-h-[75vh] overflow-y-auto">
                        <div class="flex items-center justify-between gap-2">
                            <span class="auth-v-badge px-3 py-1 rounded-full bg-purple-50 text-purple-700 border border-purple-200/80 text-[11px] font-bold font-jakarta"></span>
                            <span class="text-[11px] font-mono text-purple-500 font-bold">2FA Activo</span>
                        </div>
                        <div class="auth-v-error hidden p-3 rounded-2xl bg-rose-50 border border-rose-200 text-xs font-bold text-rose-700 font-jakarta"></div>
                        <div class="p-3.5 rounded-2xl bg-purple-50/70 border border-purple-100 text-xs text-slate-700 font-jakarta leading-relaxed">
                            <p class="auth-v-msg"></p>
                        </div>
                        <div class="auth-v-relink-wrap hidden text-center">
                            <button type="button" class="auth-v-relink-btn text-[11px] font-bold text-violet-700 hover:text-violet-900 underline font-jakarta cursor-pointer">
                                ¿No coincide tu código? Re-vincular Google Authenticator
                            </button>
                        </div>
                        <div class="auth-v-totp-box hidden p-3.5 rounded-2xl bg-violet-50/70 border border-violet-200/80 space-y-2.5 text-center">
                            <p class="text-[11px] text-violet-900 font-jakarta leading-snug">
                                Escanea este QR o copia la clave en <strong>Google Authenticator</strong> para vincular tu cuenta en este servidor:
                            </p>
                            <div class="auth-v-qr flex justify-center py-1"></div>
                            <div class="bg-white/80 border border-purple-100 rounded-xl p-2 space-y-1">
                                <p class="text-[10px] text-slate-500 font-jakarta">Clave manual:</p>
                                <code class="auth-v-secret block font-mono text-[11px] font-bold text-violet-900 break-all"></code>
                                <button type="button" class="auth-v-copy mt-1 px-2.5 py-1 rounded-lg bg-purple-100 hover:bg-purple-200 text-purple-800 text-[10px] font-bold cursor-pointer">Copiar clave</button>
                            </div>
                        </div>
                        <div>
                            <label class="auth-v-label block text-xs font-bold text-slate-700 font-jakarta mb-1.5" for="auth-verification-code"></label>
                            <input id="auth-verification-code" type="text" inputmode="numeric" autocomplete="one-time-code"
                                maxlength="6" pattern="\\d{6}" required placeholder="000000"
                                class="w-full px-4 py-3.5 text-center font-mono text-2xl font-bold tracking-[0.45em] text-violet-900 input-y2k outline-none focus:ring-2 focus:ring-purple-400">
                        </div>
                        <div class="pt-3 border-t border-purple-100 flex items-center justify-end gap-2.5">
                            <button type="button" class="auth-verification-cancel px-4 py-2.5 rounded-xl text-xs font-bold text-slate-500 hover:text-slate-700 hover:bg-slate-100 transition cursor-pointer font-jakarta">Cancelar</button>
                            <button type="submit" class="auth-v-submit btn-cyber-cute px-5 py-2.5 text-xs font-bold cursor-pointer"></button>
                        </div>
                    </div>
                </form>`;

            const form = overlay.querySelector('form');
            const input = overlay.querySelector('#auth-verification-code');
            overlay.querySelector('.auth-v-title').textContent = titulo;
            overlay.querySelector('.auth-v-subtitle').textContent = subtituloHeader;
            overlay.querySelector('.auth-v-badge').textContent = badge;
            overlay.querySelector('.auth-v-msg').textContent = mensaje;
            overlay.querySelector('.auth-v-label').textContent = labelInput;
            overlay.querySelector('.auth-v-submit').textContent = textoBoton;

            if (errorMensaje) {
                const errBox = overlay.querySelector('.auth-v-error');
                errBox.textContent = '⚠️ ' + errorMensaje;
                errBox.classList.remove('hidden');
            }

            if (totpInfo && (totpInfo.totpSecret || totpInfo.totpUri)) {
                const totpBox = overlay.querySelector('.auth-v-totp-box');
                const relinkWrap = overlay.querySelector('.auth-v-relink-wrap');
                const relinkBtn = overlay.querySelector('.auth-v-relink-btn');
                let qrRendered = false;
                const mostrarQr = () => {
                    totpBox.classList.remove('hidden');
                    if (relinkWrap) relinkWrap.classList.add('hidden');
                    if (!qrRendered) {
                        qrRendered = true;
                        overlay.querySelector('.auth-v-secret').textContent = totpInfo.totpSecret || '';
                        const otpUri = totpInfo.totpUri || `otpauth://totp/BancoIntegrador:${encodeURIComponent(totpInfo.correo || '')}?secret=${totpInfo.totpSecret}&issuer=BancoIntegrador`;
                        this._renderQrEnContenedor(overlay.querySelector('.auth-v-qr'), otpUri, totpInfo.totpQrUrl);
                    }
                };
                if (mostrarTotpInicial) {
                    mostrarQr();
                } else if (relinkWrap && relinkBtn) {
                    relinkWrap.classList.remove('hidden');
                    relinkBtn.addEventListener('click', mostrarQr);
                }
                overlay.querySelector('.auth-v-copy')?.addEventListener('click', () => {
                    if (totpInfo.totpSecret && navigator.clipboard && navigator.clipboard.writeText) {
                        navigator.clipboard.writeText(totpInfo.totpSecret).then(() => {
                            this.showToast('Clave secreta copiada al portapapeles', 'success');
                        }).catch(() => {});
                    }
                });
            }

            input.addEventListener('input', () => {
                input.value = input.value.replace(/\D/g, '').slice(0, 6);
            });

            let terminado = false;
            const cerrar = value => {
                if (terminado) return;
                terminado = true;
                overlay.remove();
                resolve(value);
            };
            overlay.querySelectorAll('.auth-verification-cancel').forEach(btn => {
                btn.addEventListener('click', () => cerrar(null));
            });
            overlay.addEventListener('click', event => {
                if (event.target === overlay) cerrar(null);
            });
            form.addEventListener('submit', event => {
                event.preventDefault();
                if (!/^\d{6}$/.test(input.value)) {
                    input.focus();
                    return;
                }
                cerrar(input.value);
            });
            document.body.appendChild(overlay);
            input.focus();
        });
    },

    mostrarEnrolamientoGoogleAuth(correo, totpSecret, totpUri, totpQrUrl) {
        return new Promise(resolve => {
            const overlay = document.createElement('div');
            overlay.className = 'fixed inset-0 bg-slate-900/50 backdrop-blur-md z-[100] flex items-center justify-center p-4 overflow-y-auto';
            overlay.innerHTML = `
                <div class="y2k-glass w-full max-w-md my-auto overflow-hidden border border-white/90 shadow-2xl bg-white/95 animate-cute-pop rounded-3xl">
                    <div class="p-5 bg-gradient-to-r from-violet-600 via-purple-600 to-fuchsia-600 text-white flex items-center gap-3">
                        <div class="w-11 h-11 rounded-2xl bg-white/20 backdrop-blur-sm border border-white/30 flex items-center justify-center text-xl shrink-0 shadow-inner">🛡️</div>
                        <div>
                            <h2 class="font-syne font-black text-base sm:text-lg leading-tight">Vincula Google Authenticator</h2>
                            <p class="text-xs text-purple-100 font-jakarta">Paso 2 de 2 · Activación de Doble Factor</p>
                        </div>
                    </div>
                    <div class="p-5 sm:p-6 space-y-4 max-h-[75vh] overflow-y-auto text-center">
                        <div class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200 text-[11px] font-bold font-jakarta">
                            ✓ Correo verificado correctamente
                        </div>
                        <p class="text-xs text-slate-600 font-jakarta leading-relaxed">
                            Escanea este código QR con <strong>Google Authenticator</strong> para activar tu doble factor (2FA).
                            Por seguridad, este QR <strong>solo se muestra una vez</strong> y no volverá a aparecer al iniciar sesión.
                        </p>
                        <div id="enroll-qr-box" class="flex justify-center py-1"></div>
                        <div class="bg-purple-50/80 border border-purple-200/80 rounded-2xl p-3 space-y-1.5">
                            <p class="text-[11px] text-slate-600 font-jakarta">Clave secreta (ingreso manual):</p>
                            <code id="enroll-secret-text" class="block font-mono text-xs font-bold text-violet-900 break-all"></code>
                            <button type="button" id="enroll-copy-btn" class="mt-1 px-3 py-1 rounded-lg bg-purple-100 hover:bg-purple-200 text-purple-800 text-[11px] font-bold cursor-pointer transition">
                                Copiar clave
                            </button>
                        </div>
                        <button type="button" id="enroll-done-btn" class="btn-cyber-cute w-full py-3 text-xs font-bold cursor-pointer">
                            Ya lo vinculé, ir a Iniciar Sesión ✦
                        </button>
                    </div>
                </div>`;

            const secretEl = overlay.querySelector('#enroll-secret-text');
            if (secretEl) secretEl.textContent = totpSecret || '';

            const qrBox = overlay.querySelector('#enroll-qr-box');
            const otpUri = totpUri || `otpauth://totp/BancoIntegrador:${encodeURIComponent(correo || '')}?secret=${totpSecret}&issuer=BancoIntegrador`;
            this._renderQrEnContenedor(qrBox, otpUri, totpQrUrl);

            overlay.querySelector('#enroll-copy-btn')?.addEventListener('click', () => {
                if (totpSecret && navigator.clipboard && navigator.clipboard.writeText) {
                    navigator.clipboard.writeText(totpSecret).then(() => {
                        this.showToast('Clave secreta copiada al portapapeles', 'success');
                    }).catch(() => {});
                }
            });

            overlay.querySelector('#enroll-done-btn')?.addEventListener('click', () => {
                overlay.remove();
                resolve();
            });

            document.body.appendChild(overlay);
        });
    },

    poblarEstados() {
        const selEstado = document.getElementById('reg-estado');
        if (!selEstado) return;
        const currentVal = selEstado.value;
        selEstado.innerHTML = '<option value="">-- Selecciona Estado --</option>';
        MexicoGeoCatalog.estados.forEach(est => {
            const opt = document.createElement('option');
            opt.value = est;
            opt.innerText = est;
            selEstado.appendChild(opt);
        });
        if (currentVal) selEstado.value = currentVal;
    },

    poblarMunicipios(estado, municipioSeleccionado = '') {
        const selMun = document.getElementById('reg-municipio');
        if (!selMun) return;
        selMun.innerHTML = '';
        if (!estado) {
            selMun.innerHTML = '<option value="">-- Selecciona Estado primero --</option>';
            this.poblarColonias([]);
            return;
        }
        selMun.innerHTML = '<option value="">-- Selecciona Municipio / Alcaldía --</option>';
        const lista = MexicoGeoCatalog.municipios[estado] || [];
        lista.forEach(mun => {
            const opt = document.createElement('option');
            opt.value = mun;
            opt.innerText = mun;
            selMun.appendChild(opt);
        });
        if (municipioSeleccionado) {
            const existe = Array.from(selMun.options).some(o => o.value.toLowerCase() === municipioSeleccionado.toLowerCase());
            if (!existe) {
                const opt = document.createElement('option');
                opt.value = municipioSeleccionado;
                opt.innerText = municipioSeleccionado;
                selMun.appendChild(opt);
            }
            for (let i = 0; i < selMun.options.length; i++) {
                if (selMun.options[i].value.toLowerCase() === municipioSeleccionado.toLowerCase()) {
                    selMun.selectedIndex = i;
                    break;
                }
            }
        }
    },

    poblarColonias(coloniasArray, coloniaSeleccionada = '') {
        const selColonia = document.getElementById('reg-colonia-select');
        const txtColonia = document.getElementById('reg-colonia-text');
        if (!selColonia) return;
        selColonia.innerHTML = '';
        if (!coloniasArray || coloniasArray.length === 0) {
            selColonia.innerHTML = '<option value="">-- Selecciona Municipio primero --</option>';
            if (txtColonia) txtColonia.classList.add('hidden');
            return;
        }
        selColonia.innerHTML = '<option value="">-- Selecciona tu colonia --</option>';
        coloniasArray.forEach(col => {
            const opt = document.createElement('option');
            opt.value = col;
            opt.innerText = col;
            selColonia.appendChild(opt);
        });
        const optOtra = document.createElement('option');
        optOtra.value = 'OTRA';
        optOtra.innerText = '✏️ Otra colonia (captura manual)';
        selColonia.appendChild(optOtra);

        if (coloniaSeleccionada) {
            selColonia.value = coloniaSeleccionada;
        } else if (coloniasArray.length > 0) {
            selColonia.selectedIndex = 1;
        }
        if (txtColonia) txtColonia.classList.add('hidden');
    },

    bindEvents() {
        // Login Form
        document.getElementById('form-login')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const email = document.getElementById('login-email').value.trim();
            const pass = document.getElementById('login-password').value;
            const btn = document.getElementById('btn-login-submit');

            btn.disabled = true;
            btn.innerHTML = 'Iniciando...';
            try {
                let res = await ApiService.login(email, pass);
                let ultimoErrorPaso = '';
                while (res.requiere2FA) {
                    const esPasoGoogle = res.paso2FA === 'GOOGLE_AUTH';
                    const totpInfo = esPasoGoogle && (res.totpSecret || res.totpUri)
                        ? {
                            correo: res.correo || email,
                            totpSecret: res.totpSecret,
                            totpUri: res.totpUri,
                            totpQrUrl: res.totpQrUrl
                        }
                        : null;
                    const esPrimeraVinculacion = esPasoGoogle && /escanea el código qr/i.test(res.mensaje || '');
                    const codigo = await this.solicitarCodigoVerificacion(
                        res.correoDestino,
                        esPasoGoogle ? 'Google Authenticator' : 'Verifica tu Correo',
                        {
                            paso: esPasoGoogle ? 'GOOGLE_AUTH' : 'CORREO',
                            badge: esPasoGoogle ? 'Paso 2 de 2 · Google Auth' : 'Paso 1 de 2 · Correo',
                            subtituloHeader: esPasoGoogle ? 'Segundo Factor (TOTP)' : 'Verificación de Inicio de Sesión',
                            mensaje: res.mensaje || (esPasoGoogle
                                ? 'Correo verificado. Ahora ingresa el token dinámico de 6 dígitos de tu app Google Authenticator.'
                                : `Se envió una notificación con tu código de 6 dígitos a ${res.correoDestino || 'tu correo registrado'}.`),
                            textoBoton: esPasoGoogle ? 'Confirmar Acceso ✦' : 'Continuar al Paso 2 →',
                            totpInfo,
                            mostrarTotpInicial: esPrimeraVinculacion,
                            errorMensaje: ultimoErrorPaso
                        }
                    );
                    if (!codigo) {
                        this.showToast('El inicio de sesión quedó pendiente de verificación.', 'info');
                        return;
                    }
                    try {
                        res = await ApiService.verificarLogin2FA(res.challengeToken, codigo);
                        ultimoErrorPaso = '';
                        if (res.requiere2FA && res.paso2FA === 'GOOGLE_AUTH') {
                            this.showToast('Correo verificado. Ahora ingresa tu código de Google Authenticator.', 'success');
                        }
                    } catch (stepErr) {
                        const errMsg = stepErr.message || 'Código inválido';
                        ultimoErrorPaso = errMsg;
                        this.showToast(errMsg, 'error');
                        const fatal = /expir|intentos|solicita uno nuevo/i.test(errMsg);
                        if (fatal) {
                            return;
                        }
                    }
                }
                if (!res.token) {
                    throw new Error('No se pudo completar la verificación de inicio de sesión.');
                }
                AuthManager.setUser({
                    nombre: res.nombre,
                    correo: res.correo,
                    clienteId: res.clienteId,
                    numeroCuenta: res.numeroCuenta,
                    saldo: res.saldo
                }, res.token);
                AppUI.showToast(`¡Bienvenido, ${res.nombre}!`, 'success');
            } catch (err) {
                AppUI.showToast(err.message || 'Credenciales incorrectas', 'error');
            } finally {
                btn.disabled = false;
                btn.innerHTML = 'Iniciar Sesión';
            }
        });

        // CURP Input Live Autocompletion (RENAPO)
        const curpInput = document.getElementById('reg-curp');
        if (curpInput) {
            curpInput.addEventListener('input', () => {
                const raw = curpInput.value.toUpperCase().replace(/[^A-Z0-9]/g, '');
                curpInput.value = raw;
                const statusPill = document.getElementById('curp-status-pill');
                const feedback = document.getElementById('curp-feedback');
                const feedbackText = document.getElementById('curp-feedback-text');

                if (raw.length === 18) {
                    if (CurpHelper.validar(raw)) {
                        const parsed = CurpHelper.desglosar(raw);
                        if (parsed) {
                            document.getElementById('reg-nacimiento').value = parsed.fechaNacimiento;
                            document.getElementById('reg-sexo').value = parsed.sexo;
                            document.getElementById('reg-estado-nac').value = parsed.entidad;
                            const rfcInput = document.getElementById('reg-rfc');
                            if (rfcInput) {
                                rfcInput.value = parsed.rfcCompleto;
                            }

                            if (statusPill) {
                                statusPill.className = 'text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 border border-emerald-300';
                                statusPill.innerText = '✓ CURP Verificada';
                            }
                            if (feedback && feedbackText) {
                                feedback.classList.remove('hidden');
                                feedbackText.innerText = `✦ ${parsed.sexo} • Nacido(a) el ${parsed.fechaNacimiento} (${parsed.edad} años) en ${parsed.entidad} • RFC SAT (13 caracteres): ${parsed.rfcCompleto}`;
                            }
                        }
                    } else {
                        if (statusPill) {
                            statusPill.className = 'text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-rose-100 text-rose-800 border border-rose-300';
                            statusPill.innerText = 'Formato inválido';
                        }
                        if (feedback) feedback.classList.add('hidden');
                    }
                } else {
                    if (statusPill) {
                        statusPill.className = 'text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-slate-100 text-slate-500 border border-slate-200';
                        statusPill.innerText = `${18 - raw.length} restantes`;
                    }
                    if (feedback) feedback.classList.add('hidden');
                }
            });
        }

        // Selectores en cascada: Estado -> Municipio / Alcaldía -> Colonias
        const selEstado = document.getElementById('reg-estado');
        if (selEstado) {
            selEstado.addEventListener('change', () => {
                const est = selEstado.value;
                this.poblarMunicipios(est);
                this.poblarColonias([]);
            });
        }

        const selMunicipio = document.getElementById('reg-municipio');
        if (selMunicipio) {
            selMunicipio.addEventListener('change', () => {
                const mun = selMunicipio.value;
                if (mun) {
                    const colonias = MexicoGeoCatalog.obtenerColonias(mun);
                    this.poblarColonias(colonias);
                } else {
                    this.poblarColonias([]);
                }
            });
        }

        // CP Input Live Autocompletion y Catálogo Postal
        const cpInput = document.getElementById('reg-cp');
        if (cpInput) {
            cpInput.addEventListener('input', () => {
                const raw = cpInput.value.replace(/\D/g, '').substring(0, 5);
                cpInput.value = raw;
                const statusPill = document.getElementById('cp-status-pill');
                const feedback = document.getElementById('cp-feedback');
                const feedbackText = document.getElementById('cp-feedback-text');
                const selColonia = document.getElementById('reg-colonia-select');
                const txtColonia = document.getElementById('reg-colonia-text');
                const selEstadoEl = document.getElementById('reg-estado');

                if (raw.length === 5) {
                    const infoCp = PostalCatalog.buscar(raw);
                    if (infoCp) {
                        const estadoNorm = (infoCp.estado === 'CDMX' || infoCp.estado === 'Distrito Federal')
                            ? 'Ciudad de México'
                            : infoCp.estado;
                        if (selEstadoEl) selEstadoEl.value = estadoNorm;
                        this.poblarMunicipios(estadoNorm, infoCp.municipio);
                        this.poblarColonias(infoCp.colonias);

                        // Enfocar selector de colonias automáticamente tras autocompletar Estado y Municipio
                        if (selColonia) {
                            setTimeout(() => selColonia.focus(), 100);
                        }

                        if (statusPill) {
                            statusPill.className = 'text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 border border-emerald-300';
                            statusPill.innerText = '✓ CP Localizado';
                        }
                        if (feedback && feedbackText) {
                            feedback.classList.remove('hidden');
                            feedbackText.innerText = `📍 ${infoCp.municipio}, ${estadoNorm}`;
                        }
                    } else {
                        if (statusPill) {
                            statusPill.className = 'text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 border border-amber-300';
                            statusPill.innerText = 'CP Manual';
                        }
                        if (txtColonia) {
                            txtColonia.classList.remove('hidden');
                            txtColonia.placeholder = 'Ingresa tu colonia';
                        }
                        if (feedback) feedback.classList.add('hidden');
                    }
                } else {
                    if (statusPill) {
                        statusPill.className = 'text-[9px] font-mono font-bold px-2 py-0.5 rounded-full bg-slate-100 text-slate-500 border border-slate-200';
                        statusPill.innerText = `${5 - raw.length} dígitos`;
                    }
                    if (feedback) feedback.classList.add('hidden');
                }
            });
        }

        const selColonia = document.getElementById('reg-colonia-select');
        if (selColonia) {
            selColonia.addEventListener('change', () => {
                const txtColonia = document.getElementById('reg-colonia-text');
                if (selColonia.value === 'OTRA' && txtColonia) {
                    txtColonia.classList.remove('hidden');
                    txtColonia.focus();
                } else if (txtColonia) {
                    txtColonia.classList.add('hidden');
                }
            });
        }

        // CP Input Autocompletion en Modal de Perfil
        const profCp = document.getElementById('prof-cp');
        if (profCp) {
            profCp.addEventListener('input', () => {
                const raw = profCp.value.replace(/\D/g, '').substring(0, 5);
                profCp.value = raw;
                if (raw.length === 5) {
                    const infoCp = PostalCatalog.buscar(raw);
                    if (infoCp) {
                        const estadoEl = document.getElementById('prof-estado');
                        const munEl = document.getElementById('prof-municipio');
                        const colEl = document.getElementById('prof-colonia');
                        if (estadoEl) estadoEl.value = (infoCp.estado === 'CDMX' || infoCp.estado === 'Distrito Federal') ? 'Ciudad de México' : infoCp.estado;
                        if (munEl) munEl.value = infoCp.municipio;
                        if (colEl && infoCp.colonias && infoCp.colonias.length) {
                            colEl.value = infoCp.colonias[0];
                        }
                        this.showToast(`✦ CP ${raw} localizado: ${infoCp.municipio}, ${infoCp.estado}`, 'info');
                    }
                }
            });
        }

        // Inicializar medidores interactivos de fuerza de contraseña
        this.bindPasswordStrength('reg-password', 'reg-pass-strength-container', 'reg-pass-strength-bar', 'reg-pass-strength-label', 'reg-rule-len', 'reg-rule-upper', 'reg-rule-num');
        this.bindPasswordStrength('forgot-new-password', 'forgot-pass-strength-container', 'forgot-pass-strength-bar', 'forgot-pass-strength-label', 'forgot-rule-len', 'forgot-rule-upper', 'forgot-rule-num');

        // Monitoreo y validación de correo y dominio en tiempo real
        const regEmail = document.getElementById('reg-email');
        if (regEmail) {
            const domainAlert = document.getElementById('reg-email-domain-alert');
            const domainAlertText = document.getElementById('reg-email-domain-alert-text');
            const alertEl = document.getElementById('reg-email-alert');
            const alertText = document.getElementById('reg-email-alert-text');
            const hintEl = document.getElementById('reg-email-hint');

            const validateDomainRealtime = () => {
                const mail = regEmail.value.trim();
                if (!mail) {
                    if (domainAlert) domainAlert.classList.add('hidden');
                    regEmail.classList.remove('border-amber-400');
                    return false;
                }

                if (mail.includes('@')) {
                    const atIndex = mail.indexOf('@');
                    const domainPart = mail.substring(atIndex + 1);

                    // Si ya empezó a escribir después del @
                    if (domainPart.length > 0) {
                        if (/\d/.test(domainPart)) {
                            if (domainAlert) domainAlert.classList.remove('hidden');
                            if (domainAlertText) domainAlertText.innerText = '⚠️ Alerta: No se permiten números después del @ en el dominio.';
                            if (hintEl) hintEl.classList.add('hidden');
                            regEmail.classList.add('border-amber-400');
                            return false;
                        }

                        if (!EmailDomainHelper.validar(mail)) {
                            if (domainAlert) domainAlert.classList.remove('hidden');
                            if (domainAlertText) domainAlertText.innerText = '⚠️ ' + EmailDomainHelper.obtenerMensajeError(mail);
                            if (hintEl) hintEl.classList.add('hidden');
                            regEmail.classList.add('border-amber-400');
                            return false;
                        }
                    }
                }

                if (domainAlert) domainAlert.classList.add('hidden');
                regEmail.classList.remove('border-amber-400');
                if (hintEl && (!alertEl || alertEl.classList.contains('hidden'))) {
                    hintEl.classList.remove('hidden');
                }
                return true;
            };

            const checkEmailInUse = async () => {
                const mail = regEmail.value.trim();
                const isValidDomain = validateDomainRealtime();

                if (!mail || !isValidDomain || !EmailDomainHelper.validar(mail)) {
                    if (alertEl) alertEl.classList.add('hidden');
                    return;
                }

                try {
                    const check = await ApiService.verificarCorreo(mail);
                    if (check && check.valido === false) {
                        if (domainAlert) domainAlert.classList.remove('hidden');
                        if (domainAlertText) domainAlertText.innerText = check.mensaje || 'Dominio no válido.';
                        if (hintEl) hintEl.classList.add('hidden');
                        regEmail.classList.add('border-amber-400');
                    } else if (check && check.enUso) {
                        if (alertEl) alertEl.classList.remove('hidden');
                        if (alertText) alertText.innerText = `Alerta: Ya existe un usuario registrado con el correo: ${mail}`;
                        if (hintEl) hintEl.classList.add('hidden');
                        regEmail.classList.add('border-rose-400');
                        AppUI.showToast(`Alerta: El correo ${mail} ya está en uso`, 'error');
                    } else {
                        if (alertEl) alertEl.classList.add('hidden');
                        regEmail.classList.remove('border-rose-400');
                    }
                } catch (_) {}
            };

            regEmail.addEventListener('input', validateDomainRealtime);
            regEmail.addEventListener('blur', checkEmailInUse);
            regEmail.addEventListener('change', checkEmailInUse);
        }

        // Register Form: 3-Step Guided Wizard Submission
        document.getElementById('form-register')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const btn = document.getElementById('btn-register-submit');

            // 1. Datos personales
            const curp = document.getElementById('reg-curp').value.trim().toUpperCase();
            const nombre = document.getElementById('reg-nombre').value.trim();
            const apPat = document.getElementById('reg-ap-paterno').value.trim();
            const apMat = document.getElementById('reg-ap-materno').value.trim();
            const rfc = document.getElementById('reg-rfc').value.trim().toUpperCase();
            const nac = document.getElementById('reg-nacimiento').value;
            const sexo = document.getElementById('reg-sexo').value.trim() || 'Masculino';
            const estadoCivil = document.getElementById('reg-estado-civil').value;
            const email = document.getElementById('reg-email').value.trim();
            const tel = document.getElementById('reg-telefono').value.trim();
            const pass = document.getElementById('reg-password').value;

            // 2. Domicilio
            const cp = document.getElementById('reg-cp').value.trim();
            const estado = document.getElementById('reg-estado').value.trim();
            const municipio = document.getElementById('reg-municipio').value.trim();
            const selColonia = document.getElementById('reg-colonia-select');
            const txtColonia = document.getElementById('reg-colonia-text');
            const colonia = (selColonia && selColonia.value && selColonia.value !== 'OTRA')
                ? selColonia.value
                : (txtColonia ? txtColonia.value.trim() : '');
            const calle = document.getElementById('reg-calle').value.trim();
            const numExt = document.getElementById('reg-num-ext').value.trim();
            const numInt = document.getElementById('reg-num-int').value.trim();

            // 3. Cuenta y capacidad financiera
            const ocupacion = document.getElementById('reg-ocupacion').value.trim();
            const empresa = document.getElementById('reg-empresa').value.trim();
            const ingreso = document.getElementById('reg-ingreso').value.trim();

            if (!ocupacion) {
                AppUI.showToast('La ocupación es obligatoria', 'error');
                AppUI.goToWizardStep(3);
                document.getElementById('reg-ocupacion').focus();
                return;
            }
            if (!empresa) {
                AppUI.showToast('La empresa / empleador es obligatorio', 'error');
                AppUI.goToWizardStep(3);
                document.getElementById('reg-empresa').focus();
                return;
            }
            if (!ingreso || parseFloat(ingreso) <= 0) {
                AppUI.showToast('El ingreso mensual debe ser mayor a 0', 'error');
                AppUI.goToWizardStep(3);
                document.getElementById('reg-ingreso').focus();
                return;
            }

            if (!EmailDomainHelper.validar(email)) {
                const errMsg = EmailDomainHelper.obtenerMensajeError(email);
                AppUI.showToast(errMsg, 'error');
                AppUI.goToWizardStep(1);
                document.getElementById('reg-email')?.focus();
                return;
            }

            const payload = {
                correo: email,
                password: pass,
                nombre: nombre.substring(0, 50),
                segundoNombre: '',
                apellidoPaterno: apPat.substring(0, 50),
                apellidoMaterno: apMat.substring(0, 50),
                curp: curp,
                rfc: rfc,
                fechaNacimiento: nac,
                sexo: sexo,
                nacionalidad: 'Mexicana',
                estadoCivil: estadoCivil,
                telefonoMovil: tel,
                telefonoAlternativo: null,
                ocupacion: ocupacion,
                empresa: empresa,
                ingresoMensual: parseFloat(ingreso),
                calle: calle,
                numeroExterior: numExt,
                numeroInterior: numInt || null,
                colonia: colonia,
                municipio: municipio,
                estado: estado,
                codigoPostal: cp,
                pais: 'México'
            };

            btn.disabled = true;
            btn.innerHTML = '✦ Enviando código de verificación...';
            try {
                const challenge = await ApiService.registro(payload);
                const codigo = await this.solicitarCodigoVerificacion(
                    challenge.correoDestino,
                    'Verifica tu Correo',
                    {
                        paso: 'CORREO',
                        badge: 'Paso 1 de 2 · Registro',
                        subtituloHeader: 'Activación de Cuenta',
                        mensaje: `Ingresa el código de 6 dígitos enviado a ${challenge.correoDestino || 'tu correo registrado'} para activar tu cuenta.`,
                        textoBoton: 'Activar Cuenta ✦'
                    }
                );
                if (!codigo) {
                    this.showToast('Tu cuenta no se activó. Puedes volver a enviar el registro para solicitar otro código.', 'info');
                    return;
                }
                const regResult = await ApiService.verificarRegistro(challenge.challengeToken, codigo);
                if (regResult && (regResult.totpSecret || regResult.totpUri)) {
                    await this.mostrarEnrolamientoGoogleAuth(
                        regResult.correo || email,
                        regResult.totpSecret,
                        regResult.totpUri,
                        regResult.totpQrUrl
                    );
                }
                AppUI.showToast('¡Cuenta digital creada con éxito! Ya puedes iniciar sesión con tus credenciales.', 'success');
                AppUI.switchAuthTab('login');
                const loginEmail = document.getElementById('login-email');
                const loginPass = document.getElementById('login-password');
                if (loginEmail) loginEmail.value = email;
                if (loginPass) loginPass.value = pass;
            } catch (err) {
                const msg = err.message || 'Error al completar el registro';
                if (msg.toLowerCase().includes('dominio') || msg.toLowerCase().includes('números') || msg.toLowerCase().includes('letras al azar')) {
                    AppUI.goToWizardStep(1);
                    const domainAlert = document.getElementById('reg-email-domain-alert');
                    const domainAlertText = document.getElementById('reg-email-domain-alert-text');
                    if (domainAlert) domainAlert.classList.remove('hidden');
                    if (domainAlertText) domainAlertText.innerText = '⚠️ ' + msg;
                    document.getElementById('reg-email')?.classList.add('border-amber-400');
                    document.getElementById('reg-email')?.focus();
                } else if (msg.toLowerCase().includes('correo') && (msg.toLowerCase().includes('en uso') || msg.toLowerCase().includes('registrado') || msg.toLowerCase().includes('existe'))) {
                    alert(msg);
                    AppUI.goToWizardStep(1);
                    const alertEl = document.getElementById('reg-email-alert');
                    const alertText = document.getElementById('reg-email-alert-text');
                    if (alertEl) alertEl.classList.remove('hidden');
                    if (alertText) alertText.innerText = msg;
                    document.getElementById('reg-email-hint')?.classList.add('hidden');
                    document.getElementById('reg-email')?.focus();
                }
                AppUI.showToast(msg, 'error');
            } finally {
                btn.disabled = false;
                btn.innerHTML = '✦ Finalizar Registro y Abrir Cuenta';
            }
        });

        // Search & Filter
        document.getElementById('search-catalog')?.addEventListener('input', () => this.filterCatalog());

        // Profile & Address Form Submission (Validaciones estrictas del backend)
        document.getElementById('form-perfil')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const calle = document.getElementById('prof-calle').value.trim();
            const numExt = document.getElementById('prof-num-ext').value.trim();
            const numInt = document.getElementById('prof-num-int').value.trim();
            const colonia = document.getElementById('prof-colonia').value.trim();
            const municipio = document.getElementById('prof-municipio').value.trim();
            const estado = document.getElementById('prof-estado').value.trim();
            const cp = document.getElementById('prof-cp').value.trim();
            const pais = document.getElementById('prof-pais').value.trim();

            const tel = document.getElementById('prof-tel').value.trim();
            const ocupacion = document.getElementById('prof-ocupacion').value.trim();

            // 1. Validar Domicilio
            if (!calle || calle.length > 100) {
                AppUI.showToast('La calle es obligatoria (máximo 100 caracteres)', 'error');
                document.getElementById('prof-calle').focus();
                return;
            }
            if (!numExt || !/^\d{1,15}$/.test(numExt)) {
                AppUI.showToast('En campos numéricos solo debe ingresar números (número exterior hasta 15 dígitos)', 'error');
                document.getElementById('prof-num-ext').focus();
                return;
            }
            if (!colonia || colonia.length > 80) {
                AppUI.showToast('La colonia es obligatoria (máximo 80 caracteres)', 'error');
                document.getElementById('prof-colonia').focus();
                return;
            }
            const textoRegex = /^[\p{L}]+(?: [\p{L}]+)*$/u;
            if (!municipio || !textoRegex.test(municipio)) {
                AppUI.showToast('En campo de texto solo debe ingresar texto y no caracteres especiales para municipio', 'error');
                document.getElementById('prof-municipio').focus();
                return;
            }
            if (!estado || !textoRegex.test(estado)) {
                AppUI.showToast('En campo de texto solo debe ingresar texto y no caracteres especiales para estado', 'error');
                document.getElementById('prof-estado').focus();
                return;
            }
            if (!cp || !/^\d{5}$/.test(cp)) {
                AppUI.showToast('En campos numéricos solo debe ingresar números (el código postal debe contener exactamente 5 dígitos)', 'error');
                document.getElementById('prof-cp').focus();
                return;
            }
            if (!pais || !textoRegex.test(pais)) {
                AppUI.showToast('En campo de texto solo debe ingresar texto y no caracteres especiales para país', 'error');
                document.getElementById('prof-pais').focus();
                return;
            }

            // 2. Validar Datos de Contacto
            if (!tel || !/^\d{10}$/.test(tel)) {
                AppUI.showToast('El teléfono móvil debe contener exactamente 10 dígitos numéricos', 'error');
                document.getElementById('prof-tel').focus();
                return;
            }
            if (!ocupacion || !textoRegex.test(ocupacion)) {
                AppUI.showToast('En campo de texto solo debe ingresar texto y no caracteres especiales para ocupación', 'error');
                document.getElementById('prof-ocupacion').focus();
                return;
            }

            const estadoCivil = document.getElementById('prof-estado-civil')?.value;
            const telAlt = document.getElementById('prof-tel-alt')?.value.trim();
            const empresa = document.getElementById('prof-empresa')?.value.trim();
            const ingreso = document.getElementById('prof-ingreso')?.value.trim();

            const user = AuthManager.getUser() || {};
            const payload = {
                correoElectronico: user.correo,
                telefonoMovil: tel,
                ocupacion: ocupacion,
                estadoCivil: estadoCivil || 'Soltero',
                domicilio: {
                    calle: calle,
                    numeroExterior: numExt,
                    numeroInterior: numInt || null,
                    colonia: colonia,
                    municipio: municipio,
                    estado: estado,
                    codigoPostal: cp,
                    pais: pais
                }
            };

            if (telAlt) payload.telefonoAlternativo = telAlt;
            if (empresa) payload.empresa = empresa;
            if (ingreso && !isNaN(Number(ingreso))) payload.ingresoMensual = Number(ingreso);

            // Respetar reglas regulatorias: enviar CURP y RFC solo como localizadores oficiales
            const rfcOficial = document.getElementById('prof-rfc')?.value.trim();
            const curpOficial = document.getElementById('prof-curp')?.value.trim();
            if (rfcOficial) payload.rfc = rfcOficial;
            if (curpOficial) payload.curp = curpOficial;

            await AppUI.processProfileSave(payload);
        });

        // Sincronizar inputs del formulario de perfil hacia el JSON en tiempo real
        document.querySelectorAll('#form-perfil input, #form-perfil select').forEach(input => {
            input.addEventListener('input', () => this.syncFormToJson());
            input.addEventListener('change', () => this.syncFormToJson());
        });
    },

    async goToWizardStep(targetStep) {
        // Validación previa si se intenta avanzar de paso
        if (targetStep === 2 && this.currentWizardStep === 1) {
            const curp = document.getElementById('reg-curp').value.trim().toUpperCase();
            const nombre = document.getElementById('reg-nombre').value.trim();
            const apPat = document.getElementById('reg-ap-paterno').value.trim();
            const apMat = document.getElementById('reg-ap-materno').value.trim();
            const rfc = document.getElementById('reg-rfc').value.trim().toUpperCase();
            const email = document.getElementById('reg-email').value.trim();
            const tel = document.getElementById('reg-telefono').value.trim();
            const pass = document.getElementById('reg-password').value;

            if (!CurpHelper.validar(curp)) {
                AppUI.showToast('Ingresa una CURP válida de 18 caracteres oficial', 'error');
                document.getElementById('reg-curp').focus();
                return;
            }

            const infoCurp = CurpHelper.desglosar(curp);
            if (infoCurp && !infoCurp.esMayorDeEdad) {
                AppUI.showToast(`El titular debe ser mayor de 18 años (Edad detectada: ${infoCurp.edad} años)`, 'error');
                return;
            }

            const nombreRegex = /^[\p{L}]+(?: [\p{L}]+)*$/u;
            if (!nombre || !nombreRegex.test(nombre)) {
                AppUI.showToast('El nombre solo debe contener texto (sin números ni caracteres especiales)', 'error');
                document.getElementById('reg-nombre').focus();
                return;
            }
            if (nombre.length > 50) {
                AppUI.showToast('El nombre no puede exceder 50 caracteres', 'error');
                document.getElementById('reg-nombre').focus();
                return;
            }
            if (!apPat || !nombreRegex.test(apPat)) {
                AppUI.showToast('El apellido paterno solo debe contener texto', 'error');
                document.getElementById('reg-ap-paterno').focus();
                return;
            }
            if (apPat.length > 50) {
                AppUI.showToast('El apellido paterno no puede exceder 50 caracteres', 'error');
                document.getElementById('reg-ap-paterno').focus();
                return;
            }
            if (!apMat || !nombreRegex.test(apMat)) {
                AppUI.showToast('El apellido materno solo debe contener texto', 'error');
                document.getElementById('reg-ap-materno').focus();
                return;
            }
            if (apMat.length > 50) {
                AppUI.showToast('El apellido materno no puede exceder 50 caracteres', 'error');
                document.getElementById('reg-ap-materno').focus();
                return;
            }
            if (!rfc || !/^[A-ZÑ&]{3,4}\d{6}[A-Z0-9]{3}$/i.test(rfc)) {
                AppUI.showToast('El RFC debe ser válido con homoclave oficial de 12 o 13 caracteres', 'error');
                document.getElementById('reg-rfc').focus();
                return;
            }
            if (!email || !EmailDomainHelper.validar(email)) {
                const errMsg = EmailDomainHelper.obtenerMensajeError(email);
                AppUI.showToast(errMsg, 'error');
                const domainAlert = document.getElementById('reg-email-domain-alert');
                const domainAlertText = document.getElementById('reg-email-domain-alert-text');
                if (domainAlert) domainAlert.classList.remove('hidden');
                if (domainAlertText) domainAlertText.innerText = '⚠️ ' + errMsg;
                document.getElementById('reg-email')?.classList.add('border-amber-400');
                document.getElementById('reg-email')?.focus();
                return;
            }

            // Validar en tiempo real si el correo tiene dominio válido y si ya está registrado antes de permitir avanzar
            try {
                const check = await ApiService.verificarCorreo(email);
                if (check && check.valido === false) {
                    const domainAlert = document.getElementById('reg-email-domain-alert');
                    const domainAlertText = document.getElementById('reg-email-domain-alert-text');
                    if (domainAlert) domainAlert.classList.remove('hidden');
                    if (domainAlertText) domainAlertText.innerText = check.mensaje || 'Dominio no válido.';
                    document.getElementById('reg-email')?.classList.add('border-amber-400');
                    AppUI.showToast(check.mensaje || 'El dominio del correo no es válido.', 'error');
                    document.getElementById('reg-email')?.focus();
                    return;
                }
                if (check && check.enUso) {
                    const alertEl = document.getElementById('reg-email-alert');
                    const alertText = document.getElementById('reg-email-alert-text');
                    if (alertEl) alertEl.classList.remove('hidden');
                    if (alertText) alertText.innerText = `Alerta: Ya existe un usuario registrado con el correo: ${email}`;
                    document.getElementById('reg-email-hint')?.classList.add('hidden');
                    document.getElementById('reg-email')?.classList.add('border-rose-400');
                    alert(`Alerta: Ya existe un usuario registrado con el correo: ${email}.\nPor favor ingresa otro correo o inicia sesión.`);
                    AppUI.showToast(`Alerta: El correo ${email} ya está registrado`, 'error');
                    document.getElementById('reg-email').focus();
                    return;
                }
            } catch (err) {
                console.warn('Verificación previa de correo:', err);
            }

            if (!tel || !/^\d{10}$/.test(tel)) {
                AppUI.showToast('El teléfono móvil debe contener exactamente 10 dígitos numéricos', 'error');
                document.getElementById('reg-telefono').focus();
                return;
            }
            if (!pass || pass.length < 6 || pass.length > 50) {
                AppUI.showToast('La contraseña debe tener al menos 6 caracteres (máximo 50)', 'error');
                document.getElementById('reg-password').focus();
                return;
            }
        }

        if (targetStep === 2) {
            const selEstado = document.getElementById('reg-estado');
            const estNac = document.getElementById('reg-estado-nac')?.value?.trim();
            if (selEstado && !selEstado.value && estNac) {
                const match = MexicoGeoCatalog.estados.find(e => e.toLowerCase() === estNac.toLowerCase());
                if (match) {
                    selEstado.value = match;
                    this.poblarMunicipios(match);
                }
            }
        }

        if (targetStep === 3 && this.currentWizardStep === 2) {
            const cp = document.getElementById('reg-cp').value.trim();
            const estado = document.getElementById('reg-estado').value.trim();
            const municipio = document.getElementById('reg-municipio').value.trim();
            const calle = document.getElementById('reg-calle').value.trim();
            const numExt = document.getElementById('reg-num-ext').value.trim();
            
            const selColonia = document.getElementById('reg-colonia-select');
            const txtColonia = document.getElementById('reg-colonia-text');
            const colonia = (selColonia && selColonia.value && selColonia.value !== 'OTRA')
                ? selColonia.value
                : (txtColonia ? txtColonia.value.trim() : '');

            if (!cp || !/^\d{5}$/.test(cp)) {
                AppUI.showToast('El código postal debe contener exactamente 5 dígitos numéricos', 'error');
                document.getElementById('reg-cp').focus();
                return;
            }
            if (!estado) {
                AppUI.showToast('El estado es obligatorio', 'error');
                document.getElementById('reg-estado').focus();
                return;
            }
            if (!municipio) {
                AppUI.showToast('El municipio / alcaldía es obligatorio', 'error');
                document.getElementById('reg-municipio').focus();
                return;
            }
            if (!colonia) {
                AppUI.showToast('Selecciona o escribe tu colonia', 'error');
                return;
            }
            if (!calle) {
                AppUI.showToast('La calle es obligatoria', 'error');
                document.getElementById('reg-calle').focus();
                return;
            }
            if (!numExt || !/^\d{1,15}$/.test(numExt)) {
                AppUI.showToast('El número exterior debe contener solo dígitos', 'error');
                document.getElementById('reg-num-ext').focus();
                return;
            }

            // Previsualización de número de cuenta
            const randomSuffix = Math.floor(1000 + Math.random() * 9000);
            const prevAcc = document.getElementById('reg-preview-cuenta');
            if (prevAcc) prevAcc.innerText = `4000 •••• •••• ${randomSuffix}`;
        }

        // Cambio visual de pasos
        [1, 2, 3].forEach(s => {
            const stepEl = document.getElementById(`wizard-step-${s}`);
            const badgeEl = document.getElementById(`step-badge-${s}`);
            if (stepEl) {
                if (s === targetStep) {
                    stepEl.classList.remove('hidden');
                } else {
                    stepEl.classList.add('hidden');
                }
            }
            if (badgeEl) {
                if (s === targetStep) {
                    badgeEl.className = 'flex items-center gap-1.5 text-purple-700 font-extrabold';
                    const circle = badgeEl.querySelector('span');
                    if (circle) circle.className = 'w-5 h-5 rounded-full bg-purple-600 text-white flex items-center justify-center text-[10px] font-bold';
                } else if (s < targetStep) {
                    badgeEl.className = 'flex items-center gap-1.5 text-emerald-600 font-bold';
                    const circle = badgeEl.querySelector('span');
                    if (circle) circle.className = 'w-5 h-5 rounded-full bg-emerald-500 text-white flex items-center justify-center text-[10px] font-bold';
                } else {
                    badgeEl.className = 'flex items-center gap-1.5 text-slate-400';
                    const circle = badgeEl.querySelector('span');
                    if (circle) circle.className = 'w-5 h-5 rounded-full bg-slate-200 text-slate-600 flex items-center justify-center text-[10px]';
                }
            }
        });

        const bar = document.getElementById('wizard-progress-bar');
        if (bar) {
            bar.style.width = targetStep === 1 ? '33%' : (targetStep === 2 ? '66%' : '100%');
        }

        this.currentWizardStep = targetStep;
    },

    applyEmailDomain(domain) {
        const input = document.getElementById('reg-email');
        if (!input) return;
        const currentVal = input.value.trim();
        let username = '';
        if (currentVal.includes('@')) {
            username = currentVal.substring(0, currentVal.indexOf('@')).trim();
        } else {
            username = currentVal;
        }
        if (username) {
            input.value = `${username}${domain}`;
        } else {
            input.value = domain;
            input.focus();
            input.setSelectionRange(0, 0);
        }
        input.dispatchEvent(new Event('input'));
        input.dispatchEvent(new Event('change'));
    },

    switchAuthTab(tab) {
        const tabLogin = document.getElementById('tab-btn-login');
        const tabRegister = document.getElementById('tab-btn-register');
        const formLogin = document.getElementById('form-login');
        const formRegister = document.getElementById('form-register');
        const authContainer = document.getElementById('auth-card-container');

        if (tab === 'login') {
            tabLogin.className = 'flex-1 py-2.5 text-xs font-bold rounded-xl bg-gradient-to-r from-violet-600 via-purple-600 to-fuchsia-500 text-white shadow-md shadow-purple-500/25 transition-all duration-300';
            tabRegister.className = 'flex-1 py-2.5 text-xs font-bold rounded-xl text-slate-500 hover:text-slate-800 transition-all duration-300';
            formLogin.classList.remove('hidden');
            formRegister.classList.add('hidden');
            if (authContainer) {
                authContainer.classList.remove('max-w-4xl', 'xl:max-w-5xl', 'max-w-2xl');
                authContainer.classList.add('max-w-md');
            }
        } else {
            tabRegister.className = 'flex-1 py-2.5 text-xs font-bold rounded-xl bg-gradient-to-r from-violet-600 via-purple-600 to-fuchsia-500 text-white shadow-md shadow-purple-500/25 transition-all duration-300';
            tabLogin.className = 'flex-1 py-2.5 text-xs font-bold rounded-xl text-slate-500 hover:text-slate-800 transition-all duration-300';
            formRegister.classList.remove('hidden');
            formLogin.classList.add('hidden');
            if (authContainer) {
                authContainer.classList.remove('max-w-md');
                authContainer.classList.add('max-w-4xl', 'xl:max-w-5xl');
            }
            this.goToWizardStep(1);
        }
    },

    switchAppSection(section) {
        const secCatalog = document.getElementById('sec-catalog');
        const secHistory = document.getElementById('sec-history');
        const btnCat = document.getElementById('nav-btn-catalog');
        const btnHist = document.getElementById('nav-btn-history');

        if (section === 'catalog') {
            secCatalog.classList.remove('hidden');
            secHistory.classList.add('hidden');
            btnCat.className = 'text-xs font-bold text-violet-800 bg-violet-100/80 border border-violet-200/90 px-4 py-2 rounded-full transition-all shadow-sm';
            btnHist.className = 'text-xs font-bold text-slate-600 hover:text-violet-700 px-4 py-2 rounded-full transition-all hover:bg-white/60';
            this.loadCatalog();
        } else {
            secCatalog.classList.add('hidden');
            secHistory.classList.remove('hidden');
            btnHist.className = 'text-xs font-bold text-violet-800 bg-violet-100/80 border border-violet-200/90 px-4 py-2 rounded-full transition-all shadow-sm';
            btnCat.className = 'text-xs font-bold text-slate-600 hover:text-violet-700 px-4 py-2 rounded-full transition-all hover:bg-white/60';
            this.loadHistory();
        }
    },

    async loadCatalog() {
        const container = document.getElementById('catalog-cards-container');
        container.innerHTML = `
            <div class="col-span-full py-16 text-center text-slate-400">
                <div class="inline-block animate-spin rounded-full h-8 w-8 border-3 border-violet-400 border-t-transparent"></div>
                <p class="mt-3 text-xs font-jakarta tracking-wide">✦ Conectando con servicios en tiempo real...</p>
            </div>
        `;

        try {
            this.catalogItems = await ApiService.obtenerCatalogo();
            this.renderCategories();
            this.filterCatalog();
        } catch (err) {
            container.innerHTML = `
                <div class="col-span-full py-12 text-center text-rose-600">
                    <p class="font-bold text-sm">Error al consultar catálogo: ${err.message}</p>
                    <button onclick="AppUI.loadCatalog()" class="mt-3 px-4 py-2 btn-cyber-cute text-xs">Reintentar</button>
                </div>
            `;
        }
    },

    renderCategories() {
        const categories = ['Todos', ...new Set(this.catalogItems.map(i => i.categoria))];
        const container = document.getElementById('category-pills-container');
        if (!container) return;

        container.innerHTML = categories.map((cat, idx) => `
            <button onclick="AppUI.selectCategory('${cat}', this)"
                class="category-pill px-3.5 py-1.5 text-xs font-bold rounded-full transition-all duration-200 ${idx === 0 ? 'bg-gradient-to-r from-violet-600 to-fuchsia-500 text-white shadow-sm shadow-purple-500/25 scale-105' : 'bg-white/80 hover:bg-white text-slate-600 border border-purple-100/80 hover:text-slate-900'}">
                ${cat === 'Todos' ? '✦ Todos' : cat}
            </button>
        `).join('');
    },

    selectedCategory: 'Todos',
    selectCategory(cat, el) {
        this.selectedCategory = cat;
        document.querySelectorAll('.category-pill').forEach(btn => {
            btn.className = 'category-pill px-3.5 py-1.5 text-xs font-bold rounded-full transition-all duration-200 bg-white/80 hover:bg-white text-slate-600 border border-purple-100/80 hover:text-slate-900';
        });
        el.className = 'category-pill px-3.5 py-1.5 text-xs font-bold rounded-full transition-all duration-200 bg-gradient-to-r from-violet-600 to-fuchsia-500 text-white shadow-sm shadow-purple-500/25 scale-105';
        this.filterCatalog();
    },

    // Dominio oficial de cada empresa: se usa para obtener su logo real (favicon de alta resolución).
    BRAND_DOMAINS: [
        [['AT&T', 'AT-T', 'AT T', 'ATT', 'IUSACELL'], 'att.com.mx'],
        [['TELCEL'], 'telcel.com'],
        [['MOVISTAR'], 'movistar.com.mx'],
        [['UNEFON'], 'unefon.com.mx'],
        [['BAIT'], 'mibait.com'],
        [['VIRGIN'], 'virginmobile.mx'],
        [['WEEX'], 'weex.mx'],
        [['CFE'], 'cfe.mx'],
        [['TELMEX'], 'telmex.com'],
        [['IZZI'], 'izzi.mx'],
        [['TOTALPLAY'], 'totalplay.com.mx'],
        [['SKY', 'VETV'], 'sky.com.mx'],
        [['DISH'], 'dish.com.mx'],
        [['MEGACABLE'], 'megacable.com.mx'],
        [['AXTEL'], 'axtel.mx'],
        [['NATURGY'], 'naturgy.com.mx'],
        [['ENGIE'], 'engie.com.mx'],
        [['INFONAVIT'], 'infonavit.org.mx'],
        [['ARABELA'], 'arabela.com'],
        [['AVON'], 'avon.com.mx'],
        [['NATURA'], 'natura.com.mx'],
        [['JAFRA'], 'jafra.com.mx'],
        [['TUPPERWARE'], 'tupperware.com.mx'],
        [['BETTERWARE'], 'betterware.com.mx'],
        [['CINEPOLIS', 'CINÉPOLIS'], 'cinepolis.com'],
        [['CINEMEX'], 'cinemex.com'],
        [['NETFLIX'], 'netflix.com'],
        [['SPOTIFY'], 'spotify.com'],
        [['XBOX'], 'xbox.com'],
        [['PLAYSTATION'], 'playstation.com'],
        [['NINTENDO'], 'nintendo.com'],
        [['STEAM'], 'steampowered.com'],
        [['ROBLOX'], 'roblox.com'],
        [['FREE FIRE', 'GARENA'], 'garena.com'],
        [['GOOGLE PLAY'], 'play.google.com'],
        [['AMAZON'], 'amazon.com.mx'],
        [['DISNEY'], 'disneyplus.com'],
        [['HBO'], 'max.com'],
        [['PARAMOUNT'], 'paramountplus.com'],
        [['BLIM'], 'blim.com'],
        [['UBER'], 'uber.com'],
        [['LIVERPOOL'], 'liverpool.com.mx'],
        [['COPPEL'], 'coppel.com'],
        [['ELEKTRA'], 'elektra.mx'],
        [['INBURSA'], 'inbursa.com'],
        [['AGUAKAN'], 'aguakan.com'],
        [['SIAPA'], 'siapa.gob.mx'],
        [['SACMEX'], 'sacmex.cdmx.gob.mx'],
        [['TELEVIA'], 'televia.com.mx'],
        [['SIX FLAGS', 'SIXFLAGS'], 'sixflags.com.mx']
    ],

    getBrandLogoUrl(servicio, producto) {
        const s = ((servicio || '') + ' ' + (producto || '')).toUpperCase();
        for (const [keys, domain] of this.BRAND_DOMAINS) {
            const match = keys.some(k => {
                const esc = k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
                return new RegExp(`(^|[^A-ZÁÉÍÓÚÑ0-9])${esc}([^A-ZÁÉÍÓÚÑ0-9]|$)`).test(s);
            });
            if (match) return `https://www.google.com/s2/favicons?domain=${domain}&sz=128`;
        }
        return null;
    },

    // Orden: logo real de la empresa -> logo del backend (si no es foto genérica) -> SVG de marca / iniciales
    resolveLogoSrc(servicio, producto, logoUrl) {
        const real = this.getBrandLogoUrl(servicio, producto);
        if (real) return real;
        if (logoUrl && !/unsplash\.com/i.test(logoUrl)) return logoUrl;
        return this.getBrandVisualSvg(servicio, producto);
    },

    getInitialsSvg(servicio) {
        const stop = ['DE', 'DEL', 'LA', 'EL', 'LOS', 'LAS', 'Y', 'E'];
        const words = (servicio || 'Servicio').replace(/[^A-Za-zÁÉÍÓÚÑáéíóúñ0-9 ]/g, ' ')
            .split(/\s+/).filter(w => w && !stop.includes(w.toUpperCase()));
        const initials = (words.length > 1 ? words[0][0] + words[1][0] : (words[0] || 'S').substring(0, 2)).toUpperCase();
        const palette = ['#7C3AED', '#DB2777', '#0284C7', '#059669', '#EA580C', '#4F46E5', '#B91C1C', '#0F766E', '#9333EA', '#CA8A04'];
        let h = 0;
        for (const ch of (servicio || '')) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
        const color = palette[h % palette.length];
        const name = (servicio || 'Servicio').trim().substring(0, 12).replace(/&/g, '&amp;').replace(/</g, '&lt;');
        return `data:image/svg+xml;utf8,${encodeURIComponent(`
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                <rect width="100" height="100" rx="20" fill="${color}"/>
                <text x="50" y="58" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="36" fill="#FFFFFF" text-anchor="middle">${initials}</text>
                <text x="50" y="84" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="700" font-size="10" fill="#FFFFFF" fill-opacity="0.85" text-anchor="middle">${name}</text>
            </svg>
        `)}`;
    },

    getBrandVisualSvg(servicio, producto) {
        const s = ((servicio || '') + ' ' + (producto || '')).toUpperCase();
        
        if (s.includes('TELCEL')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#002F6C"/>
                    <path d="M22 62 A32 32 0 0 1 78 62" fill="none" stroke="#0099FF" stroke-width="7" stroke-linecap="round"/>
                    <path d="M33 52 A20 20 0 0 1 67 52" fill="none" stroke="#FFFFFF" stroke-width="5" stroke-linecap="round"/>
                    <circle cx="50" cy="42" r="6" fill="#00E5FF"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="16" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">telcel</text>
                </svg>
            `)}`;
        }
        if (s.includes('CFE') || s.includes('LUZ') || s.includes('ELECTRICIDAD')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#006837"/>
                    <polygon points="56,12 28,48 48,48 38,88 74,42 54,42" fill="#FFCC00" stroke="#FFFFFF" stroke-width="2"/>
                    <text x="50" y="93" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="18" fill="#FFFFFF" text-anchor="middle" letter-spacing="2">CFE</text>
                </svg>
            `)}`;
        }
        if (s.includes('MOVISTAR')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#0B2742"/>
                    <path d="M20 62 C 26 32, 36 32, 42 54 C 48 32, 58 32, 64 54 C 70 32, 78 32, 82 62" fill="none" stroke="#5BC500" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>
                    <text x="50" y="85" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="800" font-size="12" fill="#FFFFFF" text-anchor="middle">movistar</text>
                </svg>
            `)}`;
        }
        if (s.includes('AT&T') || s.includes('ATT') || s.includes('AT-T')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#00A8E0"/>
                    <circle cx="50" cy="40" r="26" fill="none" stroke="#FFFFFF" stroke-width="4"/>
                    <ellipse cx="50" cy="40" rx="26" ry="12" fill="none" stroke="#FFFFFF" stroke-width="3"/>
                    <line x1="24" y1="40" x2="76" y2="40" stroke="#FFFFFF" stroke-width="3"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="16" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">AT&amp;T</text>
                </svg>
            `)}`;
        }
        if (s.includes('TELMEX')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#00529B"/>
                    <path d="M28 28 L72 28 L72 40 L56 40 L56 68 L44 68 L44 40 L28 40 Z" fill="#FFFFFF"/>
                    <circle cx="50" cy="38" r="4" fill="#00529B"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="13" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">TELMEX</text>
                </svg>
            `)}`;
        }
        if (s.includes('UNEFON')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#FFBA00"/>
                    <circle cx="50" cy="42" r="24" fill="#000000"/>
                    <text x="50" y="52" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="28" fill="#FFBA00" text-anchor="middle">!U</text>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="14" fill="#000000" text-anchor="middle" letter-spacing="1">unefon</text>
                </svg>
            `)}`;
        }
        if (s.includes('BAIT')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#99004D"/>
                    <circle cx="50" cy="42" r="22" fill="#E60073"/>
                    <path d="M38 48 A16 16 0 0 1 62 48" fill="none" stroke="#FFFFFF" stroke-width="4" stroke-linecap="round"/>
                    <circle cx="50" cy="38" r="4" fill="#FFFFFF"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="16" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">bait</text>
                </svg>
            `)}`;
        }
        if (s.includes('ABIB')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#005B94"/>
                    <path d="M25 60 A28 28 0 0 1 75 60" fill="none" stroke="#00C0F3" stroke-width="6" stroke-linecap="round"/>
                    <path d="M35 52 A18 18 0 0 1 65 52" fill="none" stroke="#FFFFFF" stroke-width="4" stroke-linecap="round"/>
                    <circle cx="50" cy="44" r="5" fill="#00C0F3"/>
                    <text x="50" y="85" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="16" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">abib</text>
                </svg>
            `)}`;
        }
        if (s.includes('INBURSA') || s.includes('ACUARIO')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#0A2540"/>
                    <path d="M25 45 C 35 30, 50 32, 60 40 C 72 35, 78 45, 72 55 C 60 52, 50 58, 38 52 C 28 58, 20 52, 25 45 Z" fill="#00D4FF"/>
                    <circle cx="65" cy="42" r="2.5" fill="#0A2540"/>
                    <text x="50" y="80" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="11" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">INBURSA</text>
                    <text x="50" y="92" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="700" font-size="9" fill="#00D4FF" text-anchor="middle">ACUARIO</text>
                </svg>
            `)}`;
        }
        if (s.includes('AGUAKAN') || s.includes('CANCUN')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#008080"/>
                    <path d="M50 16 C 36 36, 30 50, 40 66 C 45 74, 55 74, 60 66 C 70 50, 64 36, 50 16 Z" fill="#E0F7FA"/>
                    <path d="M42 52 C 45 42, 55 42, 58 52" fill="none" stroke="#00BCD4" stroke-width="3" stroke-linecap="round"/>
                    <text x="50" y="88" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="12" fill="#FFFFFF" text-anchor="middle" letter-spacing="0.5">AGUAKAN</text>
                </svg>
            `)}`;
        }
        if (s.includes('SALTILLO') || s.includes('AGSAL')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#003B71"/>
                    <path d="M50 18 C 38 38, 34 50, 42 66 C 46 73, 54 73, 58 66 C 66 50, 62 38, 50 18 Z" fill="#48CAE4"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="12" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">AGSAL</text>
                </svg>
            `)}`;
        }
        if (s.includes('DISH')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#ED1C24"/>
                    <text x="50" y="65" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="32" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">dish</text>
                </svg>
            `)}`;
        }
        if (s.includes('MEGACABLE')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#002F6C"/>
                    <circle cx="50" cy="40" r="20" fill="#FFCC00"/>
                    <text x="50" y="85" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="11" fill="#FFFFFF" text-anchor="middle" letter-spacing="0.5">MEGACABLE</text>
                </svg>
            `)}`;
        }
        if (s.includes('SKY') || s.includes('VETV')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#0072C6"/>
                    <path d="M30 52 A25 25 0 0 1 70 52" fill="none" stroke="#FFFFFF" stroke-width="5" stroke-linecap="round"/>
                    <line x1="50" y1="52" x2="62" y2="35" stroke="#FFFFFF" stroke-width="4" stroke-linecap="round"/>
                    <circle cx="64" cy="33" r="5" fill="#E60000"/>
                    <text x="50" y="85" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="17" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">sky</text>
                </svg>
            `)}`;
        }
        if (s.includes('IZZI')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#1E293B"/>
                    <text x="50" y="62" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="28" fill="#FF007F" text-anchor="middle" letter-spacing="2">izzi</text>
                    <circle cx="28" cy="32" r="4" fill="#FFB703"/>
                    <circle cx="50" cy="32" r="4" fill="#00F5D4"/>
                    <circle cx="72" cy="32" r="4" fill="#FF007F"/>
                </svg>
            `)}`;
        }
        if (s.includes('TOTALPLAY')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#0F172A"/>
                    <circle cx="38" cy="40" r="14" fill="none" stroke="#E11D48" stroke-width="5"/>
                    <circle cx="62" cy="40" r="14" fill="none" stroke="#2563EB" stroke-width="5"/>
                    <text x="50" y="83" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="12" fill="#FFFFFF" text-anchor="middle" letter-spacing="0.5">totalplay</text>
                </svg>
            `)}`;
        }
        if (s.includes('NATURGY')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#EA580C"/>
                    <path d="M50 20 C 35 40, 32 55, 42 66 C 47 71, 53 71, 58 66 C 68 55, 65 40, 50 20 Z" fill="#FACC15"/>
                    <path d="M50 40 C 44 50, 42 58, 47 63 C 50 66, 53 66, 55 63 C 59 58, 58 50, 50 40 Z" fill="#FFFFFF"/>
                    <text x="50" y="88" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="800" font-size="12" fill="#FFFFFF" text-anchor="middle">naturgy</text>
                </svg>
            `)}`;
        }
        if (s.includes('ENGIE') || s.includes('MAXIGAS')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#003B71"/>
                    <path d="M38 58 C 30 50, 35 34, 50 24 C 55 36, 68 44, 60 58 C 54 66, 42 66, 38 58 Z" fill="#00D4FF"/>
                    <path d="M46 54 C 42 48, 44 40, 50 36 C 54 42, 56 46, 52 54 Z" fill="#7CFF00"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="13" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">ENGIE</text>
                </svg>
            `)}`;
        }
        if (s.includes('GAS')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#E65100"/>
                    <path d="M50 18 C 36 38, 30 54, 40 68 C 45 74, 55 74, 60 68 C 70 54, 64 38, 50 18 Z" fill="#FFB74D"/>
                    <path d="M50 38 C 44 48, 42 56, 47 62 C 50 65, 53 65, 55 62 C 59 56, 58 48, 50 38 Z" fill="#FFFFFF"/>
                    <text x="50" y="87" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="14" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">GAS LP</text>
                </svg>
            `)}`;
        }
        if (s.includes('VIRGIN')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#D80027"/>
                    <ellipse cx="50" cy="44" rx="36" ry="24" fill="#FFFFFF"/>
                    <text x="50" y="49" font-family="Brush Script MT,cursive,sans-serif" font-style="italic" font-weight="bold" font-size="22" fill="#D80027" text-anchor="middle">Virgin</text>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="800" font-size="11" fill="#FFFFFF" text-anchor="middle" letter-spacing="2">MOBILE</text>
                </svg>
            `)}`;
        }
        if (s.includes('FREEDOMPOP')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#00C853"/>
                    <circle cx="50" cy="40" r="18" fill="#FFFFFF"/>
                    <path d="M42 40 L48 46 L58 34" fill="none" stroke="#00C853" stroke-width="4" stroke-linecap="round"/>
                    <text x="50" y="85" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="800" font-size="9" fill="#FFFFFF" text-anchor="middle">FREEDOMPOP</text>
                </svg>
            `)}`;
        }
        if (s.includes('SACMEX')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#006847"/>
                    <path d="M50 18 C 36 38, 30 52, 40 66 C 45 74, 55 74, 60 66 C 70 52, 64 38, 50 18 Z" fill="#A7F3D0"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="12" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">SACMEX</text>
                </svg>
            `)}`;
        }
        if (s.includes('SIAPA')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#004B87"/>
                    <path d="M50 18 C 36 38, 30 52, 40 66 C 45 74, 55 74, 60 66 C 70 52, 64 38, 50 18 Z" fill="#93C5FD"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="13" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">SIAPA</text>
                </svg>
            `)}`;
        }
        if (s.includes('TAG') || s.includes('PASE') || s.includes('IAVE') || s.includes('TELEVIA')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#047857"/>
                    <rect x="25" y="28" width="50" height="32" rx="6" fill="#10B981" stroke="#FFFFFF" stroke-width="2"/>
                    <path d="M40 38 A10 10 0 0 1 60 38" fill="none" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round"/>
                    <circle cx="50" cy="46" r="3" fill="#FFFFFF"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="12" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">PASE TAG</text>
                </svg>
            `)}`;
        }
        if (s.includes('SPOTIFY')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#121212"/>
                    <circle cx="50" cy="42" r="22" fill="#1DB954"/>
                    <path d="M38 36 C 46 38, 54 40, 62 44" fill="none" stroke="#121212" stroke-width="3.5" stroke-linecap="round"/>
                    <path d="M40 43 C 46 45, 52 47, 58 50" fill="none" stroke="#121212" stroke-width="3" stroke-linecap="round"/>
                    <path d="M42 50 C 46 51, 50 53, 56 55" fill="none" stroke="#121212" stroke-width="2.5" stroke-linecap="round"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="800" font-size="11" fill="#FFFFFF" text-anchor="middle">Spotify</text>
                </svg>
            `)}`;
        }
        if (s.includes('NETFLIX')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#141414"/>
                    <path d="M38 22 L46 22 L46 68 L38 68 Z" fill="#B81D24"/>
                    <path d="M54 22 L62 22 L62 68 L54 68 Z" fill="#B81D24"/>
                    <path d="M38 22 L62 68 L54 68 L38 32 Z" fill="#E50914"/>
                    <text x="50" y="88" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="11" fill="#E50914" text-anchor="middle" letter-spacing="1">NETFLIX</text>
                </svg>
            `)}`;
        }
        if (s.includes('INFONAVIT')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#C8102E"/>
                    <polygon points="50,22 28,40 34,40 34,64 66,64 66,40 72,40" fill="#FFFFFF"/>
                    <rect x="44" y="46" width="12" height="18" fill="#C8102E"/>
                    <text x="50" y="86" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="10" fill="#FFFFFF" text-anchor="middle" letter-spacing="0.5">INFONAVIT</text>
                </svg>
            `)}`;
        }
        if (s.includes('PREDIAL') || s.includes('GOBIERNO') || s.includes('TENENCIA') || s.includes('MULTAS')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#611232"/>
                    <polygon points="50,20 74,32 68,64 50,74 32,64 26,32" fill="none" stroke="#D4AF37" stroke-width="3"/>
                    <circle cx="50" cy="46" r="10" fill="#D4AF37"/>
                    <text x="50" y="88" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="10" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">GOBIERNO</text>
                </svg>
            `)}`;
        }
        if (s.includes('AGUA')) {
            return `data:image/svg+xml;utf8,${encodeURIComponent(`
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100%" height="100%">
                    <rect width="100" height="100" rx="20" fill="#0284C7"/>
                    <path d="M50 18 C 36 38, 30 52, 40 68 C 45 76, 55 76, 60 68 C 70 52, 64 38, 50 18 Z" fill="#E0F2FE"/>
                    <text x="50" y="88" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif" font-weight="900" font-size="13" fill="#FFFFFF" text-anchor="middle" letter-spacing="1">AGUA</text>
                </svg>
            `)}`;
        }
        
        return this.getInitialsSvg(servicio || producto);
    },

    getServiceDescription(servicio, producto, categoria) {
        const s = ((servicio || '') + ' ' + (producto || '')).toUpperCase();
        if (s.includes('CFE') || s.includes('LUZ') || s.includes('ELECTRICIDAD')) {
            return 'Pago directo y seguro del suministro de energía eléctrica CFE. Aplicación inmediata con número de servicio de tu aviso recibo.';
        }
        if (s.includes('TELCEL') || s.includes('MOVISTAR') || s.includes('AT&T') || s.includes('ATT') || s.includes('UNEFON') || s.includes('BAIT') || s.includes('VIRGIN') || s.includes('RECARGA')) {
            return `Recarga de saldo y paquetes de telefonía móvil ${producto || servicio} a 10 dígitos con confirmación bancaria y vigencia instantánea.`;
        }
        if (s.includes('TELMEX') || s.includes('IZZI') || s.includes('TOTALPLAY') || s.includes('MEGACABLE')) {
            return `Pago mensual de telefonía, internet de banda ancha y televisión fija ${producto || servicio} con confirmación en línea.`;
        }
        if (s.includes('SKY') || s.includes('VETV') || s.includes('DISH')) {
            return `Abono y recarga de televisión satelital ${producto || servicio} para mantener tu programación activa y señal abierta.`;
        }
        if (s.includes('AGUA') || s.includes('AGUAKAN') || s.includes('AGSAL') || s.includes('SIAPA') || s.includes('SACMEX')) {
            return `Pago de consumo y suministro de agua potable ${producto || servicio} con registro directo ante el organismo operador.`;
        }
        if (s.includes('NATURGY') || s.includes('ENGIE') || s.includes('GAS')) {
            return `Liquidación de consumo de gas natural o estacionario ${producto || servicio} con referencia de contrato oficial.`;
        }
        if (s.includes('INBURSA') || s.includes('ACUARIO')) {
            return 'Compra y pago de entradas oficiales para Acuario Inbursa con emisión de comprobante bancario digital.';
        }
        if (s.includes('TAG') || s.includes('PASE') || s.includes('IAVE') || s.includes('TELEVIA')) {
            return 'Abono de saldo para dispositivo TAG de telepeaje electrónico en autopistas urbanas y carreteras del país.';
        }
        if (categoria === 'Recargas Telefónicas') {
            return `Recarga prepago de telefonía móvil ${producto || servicio} a 10 dígitos con aplicación en tiempo real.`;
        }
        return `Pago oficial y validación en línea de ${producto || servicio} mediante la pasarela de GestoPago.`;
    },

    filterCatalog() {
        const query = (document.getElementById('search-catalog')?.value || '').toLowerCase().trim();
        const filtered = this.catalogItems.filter(item => {
            const matchesCat = this.selectedCategory === 'Todos' || item.categoria === this.selectedCategory;
            const matchesQuery = !query ||
                item.servicio.toLowerCase().includes(query) ||
                item.producto.toLowerCase().includes(query) ||
                item.categoria.toLowerCase().includes(query);
            return matchesCat && matchesQuery;
        });

        const container = document.getElementById('catalog-cards-container');
        if (!filtered.length) {
            container.innerHTML = `
                <div class="col-span-full py-16 text-center text-slate-400 font-jakarta">
                    <span class="text-3xl block mb-2">✧</span>
                    <p class="text-sm font-semibold">No se encontraron productos o servicios para tu búsqueda.</p>
                </div>
            `;
            return;
        }

        container.innerHTML = filtered.map(item => {
            const hasPrice = item.precio && item.precio > 0;
            const priceFormatted = hasPrice ? `$${Number(item.precio).toFixed(2)}` : 'Monto libre';
            const currencyFormatted = hasPrice ? 'MXN' : '';
            const fallbackSvg = this.getBrandVisualSvg(item.servicio, item.producto);
            const imageSrc = this.resolveLogoSrc(item.servicio, item.producto, item.logoUrl);
            const serviceDesc = (item.leyenda && item.leyenda.trim().length > 0)
                ? item.leyenda.trim()
                : this.getServiceDescription(item.servicio, item.producto, item.categoria);

            return `
                <div class="y2k-card p-5 flex flex-col justify-between transition-all duration-200 hover:-translate-y-1 hover:shadow-lg">
                    <div>
                        <div class="flex items-start space-x-3.5 mb-3.5">
                            <div class="w-14 h-14 p-1.5 rounded-2xl bg-white/95 border border-purple-100/80 shadow-sm flex items-center justify-center shrink-0 logo-box overflow-hidden">
                                <img src="${imageSrc}"
                                     referrerpolicy="no-referrer"
                                     alt="${item.servicio}"
                                     onerror="this.onerror=null; this.src='${fallbackSvg}';"
                                     class="max-h-full max-w-full object-contain rounded-xl">
                            </div>
                            <div class="flex-1 min-w-0">
                                <span class="holo-pill text-[10px] font-bold px-2.5 py-0.5 rounded-full inline-block mb-1">${item.categoria}</span>
                                <h3 class="font-syne font-bold text-slate-800 text-sm leading-snug line-clamp-1" title="${item.producto}">${item.producto}</h3>
                                <p class="text-xs text-slate-400 font-jakarta line-clamp-1">${item.servicio}</p>
                            </div>
                        </div>
                        <p class="text-xs text-slate-600 font-jakarta line-clamp-2 mb-3 bg-purple-50/70 p-2.5 rounded-xl border border-purple-100/70 leading-relaxed" title="${serviceDesc}">
                            ${serviceDesc}
                        </p>
                    </div>
                    <div class="pt-3 border-t border-purple-100/60 flex items-center justify-between mt-2">
                        <div class="flex items-baseline space-x-1">
                            <span class="font-mono text-base font-bold ${hasPrice ? 'text-indigo-950' : 'text-slate-600'}">${priceFormatted}</span>
                            ${currencyFormatted ? `<span class="text-[10px] font-mono text-purple-600 font-bold">${currencyFormatted}</span>` : ''}
                        </div>
                        <button onclick='AppUI.openPaymentModal(${JSON.stringify(item).replace(/'/g, "&#39;")})'
                            class="btn-cyber-cute px-4 py-2 rounded-xl text-xs font-bold text-white shadow-sm flex items-center space-x-1.5 hover:scale-105 active:scale-95 transition-transform">
                            <span>Pagar</span>
                            <span class="text-[11px]">✦</span>
                        </button>
                    </div>
                </div>
            `;
        }).join('');
    },

    getReferenceConstraints(item) {
        // Límite estricto de máximo 10 dígitos numéricos en el campo Referencia / Teléfono / Contrato
        return { maxLen: 10, digitsOnly: true };
    },

    checkReferenceFormat(servicio, producto, ref) {
        if (!ref) {
            return { valida: false, mensaje: 'Ingresa la referencia requerida para continuar', hint: 'Máximo 10 dígitos numéricos' };
        }
        const sUpper = ((servicio || '') + ' ' + (producto || '')).toUpperCase();

        // 1. Telefonía y Recargas (Telcel, Movistar, AT&T, Unefon, Bait, etc.): 10 dígitos numéricos
        if (sUpper.includes('TELCEL') || sUpper.includes('MOVISTAR') || sUpper.includes('AT&T')
                || sUpper.includes('ATT') || sUpper.includes('UNEFON') || sUpper.includes('BAIT')
                || sUpper.includes('RECARGA') || sUpper.includes('VIRGIN') || sUpper.includes('TELEFON')) {
            const esValido = /^\d{10}$/.test(ref);
            return {
                valida: esValido,
                mensaje: esValido ? 'Número celular válido para recarga' : 'El número celular debe contener exactamente 10 dígitos numéricos',
                hint: '10 dígitos numéricos (ej. 5512345678)'
            };
        }

        // 2. CFE, Telmex, Sky/VeTV: 10 dígitos numéricos
        if (sUpper.includes('CFE') || sUpper.includes('LUZ') || sUpper.includes('ELECTRICIDAD')
                || sUpper.includes('TELMEX') || sUpper.includes('SKY') || sUpper.includes('VETV')) {
            const esValido = /^\d{10}$/.test(ref);
            return {
                valida: esValido,
                mensaje: esValido ? 'Referencia validada correctamente' : 'La referencia debe contener exactamente 10 dígitos numéricos',
                hint: '10 dígitos numéricos'
            };
        }

        // 3. Validación general: 4 a 10 dígitos numéricos
        const esValido = /^\d{4,10}$/.test(ref);
        return {
            valida: esValido,
            mensaje: esValido ? 'Referencia numérica válida' : 'La referencia debe contener entre 4 y 10 dígitos numéricos',
            hint: 'Entre 4 y 10 dígitos numéricos (máximo 10)'
        };
    },

    openPaymentModal(item) {
        if (!AuthManager.isProfileCompleted()) {
            this.showToast('⚠️ Debes registrar tu domicilio oficial antes de realizar un pago.', 'error');
            this.openProfileModal(true);
            return;
        }

        this.selectedItem = item;
        this.isReferenceValid = false;

        const fallbackSvg = this.getBrandVisualSvg(item.servicio, item.producto);
        const modalLogo = document.getElementById('modal-item-logo');
        if (modalLogo) {
            modalLogo.setAttribute('referrerpolicy', 'no-referrer');
            modalLogo.onerror = function() { this.onerror = null; this.src = fallbackSvg; };
            modalLogo.src = this.resolveLogoSrc(item.servicio, item.producto, item.logoUrl);
        }
        document.getElementById('modal-item-producto').innerText = item.producto;
        document.getElementById('modal-item-servicio').innerText = item.servicio;
        document.getElementById('modal-item-categoria').innerText = item.categoria;

        const serviceDesc = (item.leyenda && item.leyenda.trim().length > 0)
            ? item.leyenda.trim()
            : this.getServiceDescription(item.servicio, item.producto, item.categoria);
        const modalDesc = document.getElementById('modal-item-descripcion');
        if (modalDesc) {
            modalDesc.innerText = serviceDesc;
        }

        const user = AuthManager.getUser();
        const inputCuenta = document.getElementById('modal-input-cuenta');
        inputCuenta.value = (user && user.numeroCuenta) ? user.numeroCuenta : '4000123456789012';

        const inputMonto = document.getElementById('modal-input-monto');
        if (item.precio && item.precio > 0) {
            inputMonto.value = Number(item.precio).toFixed(2);
            inputMonto.readOnly = true;
            inputMonto.classList.add('bg-gray-100');
        } else {
            inputMonto.value = '100.00';
            inputMonto.readOnly = false;
            inputMonto.classList.remove('bg-gray-100');
        }

        const inputRef = document.getElementById('modal-input-referencia');
        const refConstraints = this.getReferenceConstraints(item);
        inputRef.value = '';
        inputRef.maxLength = refConstraints.maxLen;
        inputRef.setAttribute('maxlength', String(refConstraints.maxLen));
        inputRef.inputMode = refConstraints.digitsOnly ? 'numeric' : 'text';
        inputRef.placeholder = item.placeholderReferencia || 'Ingresa la referencia requerida';

        const feedback = document.getElementById('ref-validation-feedback');
        const btnContinuar = document.getElementById('btn-continuar-pago');
        feedback.innerHTML = '';
        btnContinuar.disabled = true;

        // Validación reactiva en tiempo real al escribir (limita estrictamente longitud máxima)
        inputRef.oninput = () => {
            let raw = inputRef.value;
            raw = refConstraints.digitsOnly ? raw.replace(/\D/g, '') : raw.replace(/\s+/g, '');
            if (raw.length > refConstraints.maxLen) {
                raw = raw.slice(0, refConstraints.maxLen);
            }
            if (inputRef.value !== raw) {
                inputRef.value = raw;
            }
            const val = raw.trim();
            const check = this.checkReferenceFormat(item.servicio, item.producto, val);
            this.isReferenceValid = check.valida;
            btnContinuar.disabled = !check.valida;

            if (!val) {
                feedback.innerHTML = '';
            } else if (check.valida) {
                feedback.innerHTML = `
                    <div class="p-2 rounded bg-green-50 border border-green-200 text-green-800 text-xs flex items-center space-x-1.5">
                        <span class="font-bold text-sm text-green-700">✓</span>
                        <div>
                            <p class="font-bold">${check.mensaje}</p>
                            <p class="text-[10px] text-green-700">${check.hint}</p>
                        </div>
                    </div>
                `;
            } else {
                feedback.innerHTML = `
                    <div class="p-2 rounded bg-amber-50 border border-amber-200 text-amber-800 text-xs flex items-center space-x-1.5">
                        <span class="font-bold text-sm text-amber-700">⚠️</span>
                        <div>
                            <p class="font-bold">${check.mensaje}</p>
                            <p class="text-[10px] text-amber-700">Formato: ${check.hint}</p>
                        </div>
                    </div>
                `;
            }
        };

        // Reset 2FA section
        this.cachedTotpConfig = null;
        const otpInput = document.getElementById('modal-input-otp');
        if (otpInput) otpInput.value = '';
        const panelTotp = document.getElementById('panel-google-auth-info');
        if (panelTotp) panelTotp.classList.add('hidden');
        this.updateConfirmPaymentButtonState();
        const otpStatusMsg = document.getElementById('otp-status-msg');
        if (otpStatusMsg) otpStatusMsg.innerHTML = '';
        const btnOtp = document.getElementById('btn-request-otp');
        if (btnOtp) {
            btnOtp.disabled = false;
            btnOtp.innerHTML = 'Reenviar Código';
        }
        document.getElementById('sec-step-1').classList.remove('hidden');
        document.getElementById('sec-step-2').classList.add('hidden');
        document.getElementById('modal-pago').classList.remove('hidden');
    },

    closePaymentModal() {
        document.getElementById('modal-pago').classList.add('hidden');
    },

    async validateReference() {
        const ref = document.getElementById('modal-input-referencia').value.trim();
        const feedback = document.getElementById('ref-validation-feedback');
        const btnContinuar = document.getElementById('btn-continuar-pago');

        if (!ref) {
            feedback.innerHTML = `<span class="text-xs text-red-600 font-semibold">⚠️ Ingresa la referencia antes de validar</span>`;
            btnContinuar.disabled = true;
            return;
        }

        feedback.innerHTML = `<span class="text-xs text-blue-600">Validando referencia con la API...</span>`;

        try {
            const res = await ApiService.validarReferencia(this.selectedItem.idProducto, this.selectedItem.idServicio, ref);
            if (res.valida) {
                this.isReferenceValid = true;
                feedback.innerHTML = `
                    <div class="p-2 rounded bg-green-50 border border-green-200 text-green-800 text-xs">
                        <p class="font-bold">✓ ${res.mensaje}</p>
                        <p class="text-[11px] text-green-700">Formato: ${res.formatoRequerido || 'Válido'}</p>
                    </div>
                `;
                btnContinuar.disabled = false;
            } else {
                this.isReferenceValid = false;
                feedback.innerHTML = `
                    <div class="p-2 rounded bg-red-50 border border-red-200 text-red-800 text-xs">
                        <p class="font-bold">⚠️ ${res.mensaje}</p>
                        <p class="text-[11px] text-red-700">Requerido: ${res.formatoRequerido || 'Inválido'}</p>
                    </div>
                `;
                btnContinuar.disabled = true;
            }
        } catch (err) {
            this.isReferenceValid = false;
            feedback.innerHTML = `<span class="text-xs text-red-600">Error en validación: ${err.message}</span>`;
            btnContinuar.disabled = true;
        }
    },

    proceedToConfirmation() {
        if (!this.isReferenceValid) return;

        const monto = document.getElementById('modal-input-monto').value;
        const ref = document.getElementById('modal-input-referencia').value.trim();
        const cuenta = document.getElementById('modal-input-cuenta').value.trim();

        const cuentaMasked = cuenta && cuenta.length >= 4 ? `•••• •••• •••• ${cuenta.slice(-4)}` : cuenta;

        document.getElementById('sum-servicio').innerText = this.selectedItem.servicio;
        document.getElementById('sum-producto').innerText = this.selectedItem.producto;
        document.getElementById('sum-referencia').innerText = ref;
        document.getElementById('sum-cuenta').innerText = cuentaMasked;
        document.getElementById('sum-monto').innerText = `$${Number(monto).toFixed(2)} MXN`;

        const otpInput = document.getElementById('modal-input-otp');
        if (otpInput) otpInput.value = '';
        const panelTotp = document.getElementById('panel-google-auth-info');
        if (panelTotp) panelTotp.classList.add('hidden');
        this.updateConfirmPaymentButtonState();
        const otpStatusMsg = document.getElementById('otp-status-msg');
        if (otpStatusMsg) otpStatusMsg.innerHTML = '';
        const btnOtp = document.getElementById('btn-request-otp');
        if (btnOtp) {
            btnOtp.disabled = false;
            btnOtp.innerHTML = 'Reenviar Código';
        }

        document.getElementById('sec-step-1').classList.add('hidden');
        document.getElementById('sec-step-2').classList.remove('hidden');

        // Enviar automáticamente el código de autorización al correo al pasar al paso 2
        this.requestOtp();
    },

    backToStep1() {
        document.getElementById('sec-step-2').classList.add('hidden');
        document.getElementById('sec-step-1').classList.remove('hidden');
    },

    async requestOtp() {
        if (this._otpSending) return;
        this._otpSending = true;

        const btn = document.getElementById('btn-request-otp');
        const statusEl = document.getElementById('otp-status-msg');
        if (btn) {
            btn.disabled = true;
            btn.innerHTML = 'Enviando código...';
        }
        if (statusEl && !statusEl.innerHTML.trim()) {
            statusEl.innerHTML = `
                <div class="p-2.5 bg-purple-50/70 text-purple-800 text-xs rounded-xl border border-purple-100">
                    Enviando código de autorización a tu correo registrado...
                </div>
            `;
        }

        try {
            const user = AuthManager.getUser();
            const cuenta = document.getElementById('modal-input-cuenta').value.trim();
            const idCliente = user ? user.clienteId : null;
            const correo = user ? user.correo : null;

            const res = await ApiService.solicitar2FA(idCliente, cuenta, correo);
            if (res && (res.totpSecret || res.totpQrUrl)) {
                this.cachedTotpConfig = {
                    secret: res.totpSecret,
                    qrUrl: res.totpQrUrl,
                    otpauthUri: res.totpUri
                };
                const secretEl = document.getElementById('google-auth-secret-text');
                const qrEl = document.getElementById('google-auth-qr-img');
                if (secretEl && res.totpSecret) secretEl.innerText = res.totpSecret;
                if (qrEl && res.totpQrUrl) qrEl.src = res.totpQrUrl;
            }
            AppUI.showToast(`Código de autorización enviado al correo registrado`, 'success');

            const destinoRaw = (res && res.correoDestino) || correo || 'tu correo registrado';
            const destinoSeguro = String(destinoRaw).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

            const infoHtml = `
                <div class="p-3 bg-purple-50 text-purple-900 text-xs rounded-xl border border-purple-200 space-y-1">
                    <p class="font-bold flex items-center space-x-1.5">
                        <span class="text-emerald-600 font-black text-sm">✓</span>
                        <span>Código enviado a: <span class="font-mono text-purple-800 font-bold">${destinoSeguro}</span></span>
                    </p>
                    <p class="text-[11px] text-slate-600">Ingresa el código de seguridad de 6 dígitos que enviamos a tu correo para autorizar esta compra.</p>
                </div>
            `;
            if (statusEl) statusEl.innerHTML = infoHtml;
            const otpInput = document.getElementById('modal-input-otp');
            if (otpInput) {
                otpInput.value = '';
                otpInput.focus();
            }
        } catch (err) {
            AppUI.showToast(err.message, 'error');
            if (statusEl) {
                const msgSeguro = String(err.message || 'Error al enviar el código').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
                statusEl.innerHTML = `
                    <div class="p-2.5 bg-rose-50 text-rose-800 text-xs rounded-xl border border-rose-200">
                        No se pudo enviar el código (${msgSeguro}). Pulsa <b>Reenviar Código</b> para intentarlo de nuevo.
                    </div>
                `;
            }
        } finally {
            this._otpSending = false;
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = 'Reenviar Código';
            }
        }
    },

    async toggleGoogleAuthPanel() {
        const panel = document.getElementById('panel-google-auth-info');
        if (!panel) return;

        const isHidden = panel.classList.contains('hidden');
        if (isHidden) {
            panel.classList.remove('hidden');
            const secretEl = document.getElementById('google-auth-secret-text');
            const qrEl = document.getElementById('google-auth-qr-img');

            if (!this.cachedTotpConfig) {
                try {
                    const user = AuthManager.getUser();
                    const idCliente = user ? user.clienteId : null;
                    const correo = user ? user.correo : null;
                    const config = await ApiService.obtenerConfiguracion2FA(idCliente, correo);
                    this.cachedTotpConfig = config;
                    if (secretEl) secretEl.innerText = config.secret || 'JBSWY3DPEHPK3PXP';
                    if (qrEl && config.qrUrl) qrEl.src = config.qrUrl;
                } catch (e) {
                    console.warn('Carga de configuración Google Auth:', e);
                }
            } else {
                if (secretEl) secretEl.innerText = this.cachedTotpConfig.secret;
                if (qrEl && this.cachedTotpConfig.qrUrl) qrEl.src = this.cachedTotpConfig.qrUrl;
            }
        } else {
            panel.classList.add('hidden');
        }
    },

    copyGoogleAuthSecret() {
        const secretEl = document.getElementById('google-auth-secret-text');
        const text = secretEl ? secretEl.innerText.trim() : '';
        if (text && text !== 'Cargando...') {
            navigator.clipboard.writeText(text).then(() => {
                AppUI.showToast('Clave copiada al portapapeles. Pégala en tu app Google Authenticator', 'success');
            }).catch(() => {
                AppUI.showToast(`Clave: ${text}`, 'info');
            });
        }
    },

    updateConfirmPaymentButtonState() {
        const otpInput = document.getElementById('modal-input-otp');
        const btn = document.getElementById('btn-confirm-payment');
        if (!btn) return;
        const val = otpInput ? otpInput.value.trim() : '';
        btn.disabled = !/^\d{6}$/.test(val);
    },

    async confirmPayment() {
        const otp = document.getElementById('modal-input-otp').value.trim();
        if (!/^\d{6}$/.test(otp)) {
            this.showToast('Ingresa el código de 6 dígitos enviado a tu correo o de Google Authenticator para confirmar el pago.', 'error');
            document.getElementById('modal-input-otp')?.focus();
            return;
        }
        const monto = parseFloat(document.getElementById('modal-input-monto').value);
        const ref = document.getElementById('modal-input-referencia').value.trim();
        const cuenta = document.getElementById('modal-input-cuenta').value.trim();
        const btn = document.getElementById('btn-confirm-payment');

        btn.disabled = true;
        btn.innerHTML = 'Procesando con GestoPago...';

        try {
            const user = AuthManager.getUser();
            const idCliente = user ? user.clienteId : null;
            const correo = user ? user.correo : null;

            // Determinar teléfono según documentación oficial de GestoPago:
            // - Para recargas telefónicas: el número celular de 10 dígitos ingresado
            // - Para servicios generales (CFE, agua, gas, casetas, etc.): estrictamente '1'
            const sName = ((this.selectedItem.servicio || '') + ' ' + (this.selectedItem.producto || '')).toUpperCase();
            const esRecarga = (this.selectedItem.idCatTipoServicio === 1) ||
                              sName.includes('TELCEL') || sName.includes('MOVISTAR') || sName.includes('AT&T') ||
                              sName.includes('ATT') || sName.includes('UNEFON') || sName.includes('BAIT') ||
                              sName.includes('RECARGA') || sName.includes('VIRGIN') || sName.includes('TELEFON');
            const telefonoGestoPago = (esRecarga && /^\d{10}$/.test(ref)) ? ref : '1';

            const req = {
                numCuenta: cuenta,
                idCliente: idCliente,
                correo: correo,
                idProducto: this.selectedItem.idProducto,
                idServicio: this.selectedItem.idServicio,
                monto: monto,
                telefono: telefonoGestoPago,
                referencia: ref,
                dobleAutentificacion: otp || null,
                unidad: '1'
            };

            const res = await ApiService.procesarPago(req);

            if (res.codigo === '2FA_REQUERIDO') {
                this.requestOtp();
                AppUI.showToast('Se requiere código de confirmación 2FA', 'info');
                return;
            }

            if (res.nuevoSaldo != null && user && res.estado) {
                user.saldo = res.nuevoSaldo;
                AuthManager.setUser(user, AuthManager.getToken());
            }

            this.closePaymentModal();
            this.showReceiptModal(res, monto, ref);
        } catch (err) {
            this.closePaymentModal();
            const user = AuthManager.getUser();
            const errorRes = {
                estado: false,
                codigo: 'ERROR_CONEXION',
                mensaje: 'Error al procesar el pago con la API de GestoPago.',
                motivoRechazo: err.message || 'No fue posible consumir la API externa de GestoPago (sendTx.do). Verifique conectividad y credenciales.',
                folioTransaccion: 'TX-REJ-' + Date.now().toString(36).toUpperCase(),
                numeroAutorizacion: 'AUT-' + Math.floor(100000 + Math.random() * 900000),
                numeroCuenta: cuenta,
                saldoAnterior: user ? user.saldo : null,
                nuevoSaldo: user ? user.saldo : null,
                producto: this.selectedItem?.producto || 'Producto de Catálogo',
                servicio: this.selectedItem?.servicio || 'Servicio GestoPago',
                upc: this.selectedItem?.idProducto || '750100012345',
                leyenda: this.selectedItem?.leyenda || 'Para aclaraciones o reclamos comuníquese al centro de soporte GestoPago (800-GESTOPAGO).',
                fechaHora: new Date().toLocaleString('es-MX')
            };
            this.showReceiptModal(errorRes, monto, ref);
        } finally {
            btn.disabled = false;
            btn.innerHTML = 'Confirmar y Procesar Pago';
        }
    },

    parseGestoPagoResponse(raw, fallback = '') {
        if (raw == null) return { auth: null, codigoMensaje: null, mensaje: fallback, text: fallback };
        const str = String(raw).trim();
        if (!str) return { auth: null, codigoMensaje: null, mensaje: fallback, text: fallback };

        const extractTag = (tag) => {
            const m = str.match(new RegExp(`<${tag}[^>]*>([\\s\\S]*?)<\\/${tag}>`, 'i'));
            if (!m) return null;
            const inner = m[1].trim();
            return /<[^>]+>/.test(inner) ? null : inner;
        };

        const auth = extractTag('NUM_AUTORIZACION') || extractTag('numAutorizacion') || extractTag('AUTORIZACION');
        const codigoMensaje = extractTag('CODIGO_MENSAJE') || extractTag('codigoMensaje') || extractTag('CODIGO');
        const mensaje = extractTag('MENSAJE') || extractTag('message') || extractTag('DESCRIPCION') || extractTag('ERROR');

        let text = mensaje;
        if (!text) {
            if (/<[^>]+>/.test(str)) {
                text = str.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
            } else {
                text = str;
            }
        }
        return {
            auth: auth || null,
            codigoMensaje: codigoMensaje || null,
            mensaje: mensaje || null,
            text: text || fallback
        };
    },

    showReceiptModal(res, monto, ref) {
        this.lastReceiptData = { res, monto, ref };
        const isSuccess = Boolean(res && res.estado && (res.codigo === '00' || res.codigo === '200'));
        const user = AuthManager.getUser();
        const iconContainer = document.getElementById('receipt-icon-container');
        const iconSymbol = document.getElementById('receipt-icon-symbol');
        const errorBox = document.getElementById('receipt-error-box');
        const emailNotice = document.getElementById('receipt-email-notice');
        const emailNoticeText = document.getElementById('receipt-email-notice-text');
        const estatusEl = document.getElementById('receipt-estatus');

        const parsedMsg = this.parseGestoPagoResponse(res?.mensaje);
        const parsedMotivo = this.parseGestoPagoResponse(res?.motivoRechazo);
        const parsedAuth = this.parseGestoPagoResponse(res?.numeroAutorizacion);
        const cleanAuth = parsedAuth.auth || parsedMsg.auth || parsedMotivo.auth || (!/<[^>]+>/.test(String(res?.numeroAutorizacion || '')) ? res?.numeroAutorizacion : null);
        const cleanMensaje = parsedMsg.mensaje || parsedMotivo.mensaje || parsedMsg.text || parsedMotivo.text;
        const codigoDetalle = parsedMotivo.codigoMensaje || parsedMsg.codigoMensaje || parsedAuth.codigoMensaje;

        if (isSuccess) {
            if (iconContainer) iconContainer.className = 'w-16 h-16 rounded-3xl bg-gradient-to-tr from-emerald-400 to-teal-500 text-white flex items-center justify-center mx-auto text-3xl font-black shadow-lg shadow-emerald-500/25';
            if (iconSymbol) iconSymbol.innerText = '✓';
            document.getElementById('receipt-status-title').innerText = '¡Pago Exitoso!';
            document.getElementById('receipt-status-title').className = 'font-syne font-black text-2xl text-emerald-900';
            document.getElementById('receipt-status-msg').innerText = cleanMensaje || 'Transacción confirmada y procesada correctamente por GestoPago.';
            if (errorBox) errorBox.classList.add('hidden');

            if (estatusEl) {
                estatusEl.innerText = '00 (Aprobado)';
                estatusEl.className = 'font-mono font-black text-emerald-700 bg-emerald-100/80 px-2.5 py-0.5 rounded-lg border border-emerald-300 text-xs shadow-sm';
            }

            const numAuth = cleanAuth ? String(cleanAuth).replace(/^AUTH-/i, '') : 'AUT-OK';
            const numVerif = res.numeroVerificacion ? String(res.numeroVerificacion).replace(/^VERIF-/i, '') : 'VER-OK';
            const authEl = document.getElementById('receipt-autorizacion');
            if (authEl) {
                authEl.innerText = numAuth;
                authEl.className = 'font-mono font-black text-purple-700 bg-purple-100/70 px-2 py-0.5 rounded-lg border border-purple-200 text-xs text-right break-all';
            }
            const verifEl = document.getElementById('receipt-verificacion');
            if (verifEl) {
                verifEl.innerText = numVerif;
                verifEl.className = 'font-mono font-black text-indigo-700 bg-indigo-100/70 px-2 py-0.5 rounded-lg border border-indigo-200 text-xs text-right break-all';
            }

            document.getElementById('receipt-monto-label').innerText = 'Importe Pagado:';
            document.getElementById('receipt-monto').innerText = `$${Number(monto).toFixed(2)} MXN`;
            document.getElementById('receipt-monto').className = 'font-mono font-black text-emerald-600 text-base text-right';
            document.getElementById('receipt-saldo-label').innerText = 'Nuevo Saldo:';
            document.getElementById('receipt-nuevo-saldo').innerText = res.nuevoSaldo != null ? `$${Number(res.nuevoSaldo).toFixed(2)} MXN` : 'N/A';

            if (emailNotice) {
                emailNotice.className = 'p-2.5 rounded-xl bg-purple-50/90 border border-purple-200/80 flex items-center space-x-2 text-purple-900 text-xs font-jakarta';
                emailNoticeText.innerText = 'Ticket digital de compra enviado a tu correo electrónico registrado';
            }
            AppUI.showToast('¡Pago procesado exitosamente! El ticket de compra ha sido enviado a tu correo.', 'success');
        } else {
            // TRANSACCIÓN NO EXITOSA / ERROR GESTOPAGO / ESTATUS -1
            if (iconContainer) iconContainer.className = 'w-16 h-16 rounded-3xl bg-gradient-to-tr from-rose-500 to-red-600 text-white flex items-center justify-center mx-auto text-3xl font-black shadow-lg shadow-rose-500/25';
            if (iconSymbol) iconSymbol.innerText = '✕';
            document.getElementById('receipt-status-title').innerText = 'Transacción No Exitosa (Estatus -1)';
            document.getElementById('receipt-status-title').className = 'font-syne font-black text-2xl text-rose-950';
            const statusReason = cleanMensaje || 'Por el momento el carrier no responde, favor de intentar más tarde.';
            document.getElementById('receipt-status-msg').innerText = statusReason;

            if (estatusEl) {
                const estCode = (res.codigo && String(res.codigo).startsWith('-')) ? res.codigo : (res.codigo || '-1');
                estatusEl.innerText = `${estCode} (Rechazada / No Procesada)`;
                estatusEl.className = 'font-mono font-black text-rose-700 bg-rose-100 px-2.5 py-0.5 rounded-lg border border-rose-300 text-xs shadow-sm text-right';
            }

            // Desplegar caja de error y razón detallada sin etiquetas XML crudas
            if (errorBox) {
                errorBox.classList.remove('hidden');
                document.getElementById('receipt-error-title').innerText = `Estatus: ${res.codigo || '-1'} - Rechazo GestoPago / Carrier`;
                const razonBase = parsedMotivo.mensaje || parsedMotivo.text || statusReason;
                document.getElementById('receipt-error-reason').innerText = codigoDetalle ? `${razonBase} (Código: ${codigoDetalle})` : razonBase;
            }

            const authEl = document.getElementById('receipt-autorizacion');
            if (authEl) {
                authEl.innerText = cleanAuth || '-1';
                authEl.className = 'font-mono font-bold text-rose-700 bg-rose-100/70 px-2 py-0.5 rounded-lg border border-rose-200 text-xs text-right break-all';
            }
            const verifEl = document.getElementById('receipt-verificacion');
            if (verifEl) {
                verifEl.innerText = res.numeroVerificacion || 'N/A';
                verifEl.className = 'font-mono text-slate-700 bg-slate-100 px-2 py-0.5 rounded-lg border border-slate-200 text-xs text-right break-all';
            }

            document.getElementById('receipt-monto-label').innerText = 'Importe Solicitado:';
            document.getElementById('receipt-monto').innerText = `$${Number(monto).toFixed(2)} MXN (Sin Cargo)`;
            document.getElementById('receipt-monto').className = 'font-mono font-bold text-rose-600 text-base text-right';
            document.getElementById('receipt-saldo-label').innerText = 'Saldo en Cuenta:';
            const saldoActual = res.nuevoSaldo != null ? res.nuevoSaldo : (res.saldoAnterior != null ? res.saldoAnterior : (user ? user.saldo : 10000));
            document.getElementById('receipt-nuevo-saldo').innerText = `$${Number(saldoActual).toFixed(2)} MXN (Intacto)`;

            if (emailNotice) {
                emailNotice.className = 'p-2.5 rounded-xl bg-amber-50/90 border border-amber-200/80 flex items-center space-x-2 text-amber-900 text-xs font-jakarta';
                emailNoticeText.innerText = 'Notificación con Estatus -1 enviada a tu correo. Tu saldo permanece intacto.';
            }
            AppUI.showToast('Transacción no procesada (Estatus -1). Se envió la notificación de rechazo a tu correo.', 'error');
        }

        const folioEl = document.getElementById('receipt-folio');
        if (folioEl) folioEl.innerText = res.folioTransaccion || 'N/A';

        const srvEl = document.getElementById('receipt-servicio');
        if (srvEl) srvEl.innerText = res.servicio || this.selectedItem?.servicio || 'Servicio GestoPago';

        const prodEl = document.getElementById('receipt-producto');
        if (prodEl) prodEl.innerText = res.producto || this.selectedItem?.producto || 'Producto de Catálogo';

        const upcEl = document.getElementById('receipt-upc');
        if (upcEl) upcEl.innerText = res.upc || this.selectedItem?.idProducto || '750100012345';

        const msgDetalleEl = document.getElementById('receipt-mensaje-detalle');
        if (msgDetalleEl) {
            msgDetalleEl.innerText = cleanMensaje || (isSuccess ? 'Transacción confirmada y procesada correctamente' : 'Por el momento el carrier no responde, favor de intentar más tarde.');
            msgDetalleEl.className = isSuccess
                ? 'font-bold text-emerald-700 text-xs text-right break-words min-w-0 leading-snug'
                : 'font-bold text-rose-700 text-xs text-right break-words min-w-0 leading-snug';
        }

        const refEl = document.getElementById('receipt-referencia');
        if (refEl) refEl.innerText = ref || 'N/A';

        const ctaEl = document.getElementById('receipt-cuenta');
        if (ctaEl) ctaEl.innerText = res.numeroCuenta || '4000123456789012';

        const fechaEl = document.getElementById('receipt-fecha');
        if (fechaEl) fechaEl.innerText = res.fechaHora || new Date().toLocaleString('es-MX');

        const leyendaEl = document.getElementById('receipt-leyenda');
        if (leyendaEl) {
            leyendaEl.innerText = res.leyenda || this.selectedItem?.leyenda || 'Para cualquier aclaración o reclamo sobre este pago, comuníquese directamente al centro de atención a clientes del proveedor o al soporte oficial de GestoPago (800-GESTOPAGO).';
        }

        const modalReceipt = document.getElementById('modal-receipt');
        modalReceipt.classList.remove('hidden');
        modalReceipt.scrollTop = 0;
        const modalCard = modalReceipt.firstElementChild;
        if (modalCard) modalCard.scrollTop = 0;
    },

    closeReceiptModal() {
        document.getElementById('modal-receipt').classList.add('hidden');
        document.getElementById('modal-share-receipt')?.classList.add('hidden');
        this.loadCatalog();
    },

    rawHistoryList: [],
    currentHistoryFilter: 'all',

    async loadHistory() {
        const tbody = document.getElementById('history-table-body');
        tbody.innerHTML = `
            <tr>
                <td colspan="7" class="py-12 text-center text-slate-400">
                    <div class="inline-block animate-spin rounded-full h-7 w-7 border-3 border-violet-400 border-t-transparent"></div>
                    <p class="mt-3 text-xs font-jakarta">Consultando transacciones...</p>
                </td>
            </tr>
        `;

        try {
            const user = AuthManager.getUser();
            const clienteId = user?.clienteId || 1;
            const cuenta = user?.numeroCuenta || this.currentAccount || '4000123456789012';
            const list = await ApiService.obtenerHistorial(clienteId, cuenta);
            this.rawHistoryList = list || [];
            this.filterHistory(this.currentHistoryFilter || 'all');
        } catch (err) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" class="py-8 text-center text-red-600 text-xs">
                        Error al consultar historial: ${err.message}
                    </td>
                </tr>
            `;
        }
    },

    filterHistory(filterType) {
        this.currentHistoryFilter = filterType || 'all';

        const filterBtns = {
            'all': document.getElementById('history-filter-all'),
            'month': document.getElementById('history-filter-month'),
            'success': document.getElementById('history-filter-success'),
            'failed': document.getElementById('history-filter-failed')
        };

        Object.keys(filterBtns).forEach(key => {
            const btn = filterBtns[key];
            if (!btn) return;
            if (key === this.currentHistoryFilter) {
                btn.className = 'px-3.5 py-1.5 rounded-full text-xs font-bold bg-purple-600 text-white shadow-sm transition-all cursor-pointer';
            } else {
                btn.className = 'px-3.5 py-1.5 rounded-full text-xs font-bold bg-purple-100 text-purple-800 hover:bg-purple-200 transition-all cursor-pointer';
            }
        });

        const list = this.rawHistoryList || [];
        const now = new Date();
        const currentYear = now.getFullYear();
        const currentMonth = now.getMonth();

        let filtered = list;
        if (filterType === 'month') {
            filtered = list.filter(tx => {
                if (!tx.fechaHora) return true;
                const d = new Date(tx.fechaHora.replace(' ', 'T'));
                if (isNaN(d.getTime())) return true;
                return d.getFullYear() === currentYear && d.getMonth() === currentMonth;
            });
        } else if (filterType === 'success') {
            filtered = list.filter(tx => (tx.estado || '').toUpperCase() === 'EXITOSA');
        } else if (filterType === 'failed') {
            filtered = list.filter(tx => {
                const est = (tx.estado || '').toUpperCase();
                const cod = String(tx.codigoRespuesta || '');
                return est === 'RECHAZADA' || est.includes('-1') || cod.includes('-1');
            });
        }

        this.renderHistoryTable(filtered);
    },

    renderHistoryTable(list) {
        const tbody = document.getElementById('history-table-body');
        if (!tbody) return;

        if (!list || !list.length) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" class="py-12 text-center text-slate-400 font-jakarta text-xs">
                        <span class="text-2xl block mb-2">✦</span>
                        No hay transacciones registradas bajo este filtro.
                    </td>
                </tr>
            `;
            return;
        }

        tbody.innerHTML = list.map(tx => {
            const isSuccess = (tx.estado || '').toUpperCase() === 'EXITOSA';
            const isRechazada = (tx.estado || '').toUpperCase() === 'RECHAZADA' || (tx.estado || '').includes('-1');
            const badgeClass = isSuccess ? 'badge-exitosa' : (isRechazada ? 'badge-rechazada' : 'badge-pendiente');

            return `
                <tr class="hover:bg-purple-50/40 transition-colors border-b border-purple-100/50">
                    <td class="py-3.5 px-4 font-mono text-xs font-bold text-slate-800">${tx.folioTransaccion}</td>
                    <td class="py-3.5 px-4">
                        <div class="flex items-center space-x-2.5">
                            <div class="w-7 h-7 rounded-lg bg-white p-0.5 border border-purple-100/80 flex items-center justify-center shrink-0 overflow-hidden">
                                <img src="${this.resolveLogoSrc(tx.servicio, tx.producto, tx.logoUrl)}"
                                     referrerpolicy="no-referrer"
                                     alt="${tx.servicio}"
                                     onerror="this.onerror=null; this.src='${this.getBrandVisualSvg(tx.servicio, tx.producto)}';"
                                     class="max-h-full max-w-full object-contain rounded">
                            </div>
                            <span class="text-xs font-bold text-slate-800 font-jakarta">${tx.producto}</span>
                        </div>
                    </td>
                    <td class="py-3.5 px-4 text-xs font-mono text-slate-600">${tx.referencia}</td>
                    <td class="py-3.5 px-4 text-xs font-mono font-bold text-slate-900">$${Number(tx.monto).toFixed(2)}</td>
                    <td class="py-3.5 px-4 text-[11px] text-slate-500 font-jakarta">${tx.fechaHora || 'Reciente'}</td>
                    <td class="py-3.5 px-4">
                        <span class="px-2.5 py-0.5 rounded-full text-[10px] font-bold ${badgeClass}">${tx.estado}</span>
                    </td>
                    <td class="py-3.5 px-4 text-right">
                        <button onclick='AppUI.viewTransactionDetail(${JSON.stringify(tx).replace(/'/g, "&#39;")})'
                            class="text-xs text-violet-700 hover:text-fuchsia-600 font-bold transition font-jakarta cursor-pointer">
                            Ver Detalle ✦
                        </button>
                    </td>
                </tr>
            `;
        }).join('');
    },

    viewTransactionDetail(tx) {
        document.getElementById('dtl-folio').innerText = tx.folioTransaccion;
        const isRechazada = (tx.estado || '').toUpperCase() === 'RECHAZADA';
        const parsedAuth = this.parseGestoPagoResponse(tx.numeroAutorizacion);
        const parsedMsg = this.parseGestoPagoResponse(tx.mensajeResultado);
        const rawAuthClean = parsedAuth.auth || parsedMsg.auth || (!/<[^>]+>/.test(String(tx.numeroAutorizacion || '')) ? tx.numeroAutorizacion : null);
        const numAuth = rawAuthClean ? String(rawAuthClean).replace(/^AUTH-/i, '') : (isRechazada ? 'N/A (No autorizada)' : 'AUT-OK');
        const numVerif = tx.numeroVerificacion ? String(tx.numeroVerificacion).replace(/^VERIF-/i, '') : (isRechazada ? 'N/A' : 'VER-OK');
        const authEl = document.getElementById('dtl-autorizacion');
        if (authEl) {
            authEl.innerText = numAuth;
            authEl.className = isRechazada
                ? 'font-mono font-bold text-rose-700 bg-rose-100/70 px-2 py-0.5 rounded-lg border border-rose-200 text-xs text-right break-all'
                : 'font-mono font-black text-purple-700 bg-purple-100/70 px-2 py-0.5 rounded-lg border border-purple-200 text-xs text-right break-all';
        }
        const verifEl = document.getElementById('dtl-verificacion');
        if (verifEl) {
            verifEl.innerText = numVerif;
            verifEl.className = isRechazada
                ? 'font-mono text-slate-500 bg-slate-100 px-2 py-0.5 rounded-lg border border-slate-200 text-xs text-right break-all'
                : 'font-mono font-black text-indigo-700 bg-indigo-100/70 px-2 py-0.5 rounded-lg border border-indigo-200 text-xs text-right break-all';
        }

        document.getElementById('dtl-estado').innerText = tx.estado;
        document.getElementById('dtl-servicio').innerText = tx.servicio;
        document.getElementById('dtl-producto').innerText = tx.producto;
        document.getElementById('dtl-referencia').innerText = tx.referencia;
        document.getElementById('dtl-monto').innerText = `$${Number(tx.monto).toFixed(2)} MXN`;
        document.getElementById('dtl-cuenta').innerText = tx.numeroCuenta;
        document.getElementById('dtl-saldo-ant').innerText = tx.saldoAnterior ? `$${Number(tx.saldoAnterior).toFixed(2)}` : 'N/A';
        document.getElementById('dtl-saldo-nuevo').innerText = tx.nuevoSaldo ? `$${Number(tx.nuevoSaldo).toFixed(2)}` : 'N/A';
        document.getElementById('dtl-fecha').innerText = tx.fechaHora || 'Reciente';
        document.getElementById('dtl-mensaje').innerText = parsedMsg.mensaje || parsedMsg.text || 'Operación procesada';

        const modalDetalle = document.getElementById('modal-detalle');
        modalDetalle.classList.remove('hidden');
        modalDetalle.scrollTop = 0;
    },

    closeDetailModal() {
        document.getElementById('modal-detalle').classList.add('hidden');
    },

    // ==========================================
    // PERFIL Y DOMICILIO OBLIGATORIO PARA PAGOS
    // ==========================================
    async checkProfileStatus() {
        const user = AuthManager.getUser();
        if (!user || !user.correo) return;

        if (AuthManager.isProfileCompleted()) {
            this.updateProfileBanner();
            return;
        }

        try {
            const cliente = await ApiService.consultarCliente(user.correo);
            const dom = cliente && cliente.domicilio;
            // Validar si el cliente ya tiene un domicilio guardado diferente al mock por defecto
            const esMock = !dom || !dom.calle || (dom.calle === 'Av. Paseo de la Reforma' && dom.numeroExterior === '100' && dom.codigoPostal === '06000');
            
            if (dom && dom.calle && !esMock) {
                AuthManager.setProfileCompleted(true);
            } else {
                AuthManager.setProfileCompleted(false);
            }
        } catch (_) {
            AuthManager.setProfileCompleted(false);
        }
        this.updateProfileBanner();
    },

    updateProfileBanner() {
        const banner = document.getElementById('banner-perfil-incompleto');
        if (!banner) return;
        if (AuthManager.isProfileCompleted()) {
            banner.classList.add('hidden');
        } else {
            banner.classList.remove('hidden');
        }
    },

    copyToClipboard(text, msg = 'Copiado al portapapeles') {
        if (!text) return;
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(text).then(() => {
                this.showToast('📋 ' + msg, 'success');
            }).catch(() => {
                this.showToast('Copiado: ' + text, 'info');
            });
        } else {
            const ta = document.createElement('textarea');
            ta.value = text;
            document.body.appendChild(ta);
            ta.select();
            document.execCommand('copy');
            document.body.removeChild(ta);
            this.showToast('📋 ' + msg, 'success');
        }
    },

    async toggleRecargaSaldoPanel(forceState) {
        const panel = document.getElementById('panel-recarga-saldo');
        if (!panel) return;
        const mostrar = typeof forceState === 'boolean' ? forceState : panel.classList.contains('hidden');
        if (mostrar) {
            panel.classList.remove('hidden');
            const titularInput = document.getElementById('recarga-titular');
            const user = AuthManager.getUser();
            let nombreExacto = this._titularCuentaActual || '';

            // Si aún no se ha cargado el cliente desde el backend, consultarlo en vivo
            if (!nombreExacto && user && (user.correo || user.numeroCuenta)) {
                if (titularInput) titularInput.value = 'Cargando titular...';
                try {
                    const cliente = await ApiService.consultarCliente(user.correo || user.numeroCuenta);
                    if (cliente) {
                        nombreExacto = [cliente.nombre, cliente.segundoNombre, cliente.apellidoPaterno, cliente.apellidoMaterno]
                            .filter(v => v && String(v).trim())
                            .join(' ')
                            .trim();
                        this._titularCuentaActual = nombreExacto;
                        if (document.getElementById('prof-nombre-completo') && nombreExacto) {
                            document.getElementById('prof-nombre-completo').value = nombreExacto;
                        }
                    }
                } catch (_) {}
            }

            if (titularInput) {
                titularInput.value = nombreExacto || document.getElementById('prof-nombre-completo')?.value || user?.nombre || '';
            }
            await this.cargarTarjetasGuardadas();
            document.getElementById('recarga-monto')?.focus();
        } else {
            panel.classList.add('hidden');
        }
    },

    async cargarTarjetasGuardadas(preferirTarjetaId = null) {
        const user = AuthManager.getUser();
        const numeroCuenta = document.getElementById('prof-banco-cuenta-raw')?.value || user?.numeroCuenta || this.currentAccount;
        const cont = document.getElementById('recarga-tarjetas-lista');
        if (!numeroCuenta || !cont) return;

        try {
            const lista = await ApiService.listarTarjetas(numeroCuenta);
            this._tarjetasGuardadas = Array.isArray(lista) ? lista : [];
        } catch (_) {
            this._tarjetasGuardadas = [];
        }

        if (this._tarjetasGuardadas.length > 0) {
            const targetId = preferirTarjetaId != null
                ? preferirTarjetaId
                : (this._tarjetaSeleccionadaId && this._tarjetasGuardadas.some(t => t.id === this._tarjetaSeleccionadaId)
                    ? this._tarjetaSeleccionadaId
                    : this._tarjetasGuardadas[0].id);
            this.seleccionarTarjetaGuardada(targetId);
        } else {
            this.seleccionarModoNuevaTarjeta();
        }
        this.renderTarjetasGuardadas();
    },

    renderTarjetasGuardadas() {
        const cont = document.getElementById('recarga-tarjetas-lista');
        if (!cont) return;
        const lista = this._tarjetasGuardadas || [];
        if (lista.length === 0) {
            cont.innerHTML = '<p class="text-[11px] text-slate-400 font-jakarta">Aún no tienes tarjetas guardadas. Ingresa una nueva abajo y se guardará automáticamente.</p>';
            return;
        }

        cont.innerHTML = '';
        lista.forEach(t => {
            const seleccionada = this._tarjetaSeleccionadaId === t.id;
            const row = document.createElement('div');
            row.className = `flex items-center justify-between gap-2 p-2.5 rounded-xl border transition cursor-pointer ${
                seleccionada
                    ? 'bg-violet-50 border-violet-400 shadow-sm'
                    : 'bg-white border-purple-100 hover:border-purple-300'
            }`;
            row.onclick = () => this.seleccionarTarjetaGuardada(t.id);

            const left = document.createElement('div');
            left.className = 'flex items-center gap-2.5 min-w-0';
            const badge = document.createElement('span');
            badge.className = `w-7 h-7 rounded-lg flex items-center justify-center text-xs font-bold shrink-0 ${
                seleccionada ? 'bg-violet-600 text-white' : 'bg-purple-100 text-purple-700'
            }`;
            badge.textContent = seleccionada ? '✓' : '💳';

            const info = document.createElement('div');
            info.className = 'min-w-0';
            const title = document.createElement('p');
            title.className = 'text-xs font-bold text-slate-800 font-mono truncate';
            title.textContent = `${t.marca || 'Tarjeta'} •••• ${t.ultimos4}${t.alias ? ` · ${t.alias}` : ''}`;
            const sub = document.createElement('p');
            sub.className = 'text-[10px] text-slate-500 font-jakarta truncate';
            sub.textContent = `${t.nombreTitular || ''} · Vence ${t.fechaVencimiento}`;
            info.appendChild(title);
            info.appendChild(sub);
            left.appendChild(badge);
            left.appendChild(info);

            const delBtn = document.createElement('button');
            delBtn.type = 'button';
            delBtn.title = 'Eliminar tarjeta';
            delBtn.className = 'px-2 py-1 rounded-lg text-xs text-rose-500 hover:bg-rose-50 transition cursor-pointer shrink-0';
            delBtn.textContent = '🗑️';
            delBtn.onclick = ev => this.eliminarTarjetaGuardada(t.id, ev);

            row.appendChild(left);
            row.appendChild(delBtn);
            cont.appendChild(row);
        });
    },

    seleccionarTarjetaGuardada(tarjetaId) {
        const lista = this._tarjetasGuardadas || [];
        const card = lista.find(t => t.id === tarjetaId);
        if (!card) {
            this.seleccionarModoNuevaTarjeta();
            return;
        }
        this._tarjetaSeleccionadaId = card.id;
        document.getElementById('recarga-campos-nueva-tarjeta')?.classList.add('hidden');
        document.getElementById('btn-guardar-tarjeta')?.classList.add('hidden');
        const infoBox = document.getElementById('recarga-tarjeta-seleccionada-info');
        const infoText = document.getElementById('recarga-tarjeta-seleccionada-texto');
        if (infoBox && infoText) {
            infoBox.classList.remove('hidden');
            infoText.textContent = `Usando ${card.marca || 'Tarjeta'} •••• ${card.ultimos4} (Vence ${card.fechaVencimiento}) · Ingresa monto y CVV.`;
        }
        this.renderTarjetasGuardadas();
    },

    seleccionarModoNuevaTarjeta() {
        this._tarjetaSeleccionadaId = null;
        document.getElementById('recarga-campos-nueva-tarjeta')?.classList.remove('hidden');
        document.getElementById('btn-guardar-tarjeta')?.classList.remove('hidden');
        document.getElementById('recarga-tarjeta-seleccionada-info')?.classList.add('hidden');
        const titularInput = document.getElementById('recarga-titular');
        if (titularInput) {
            titularInput.value = this._titularCuentaActual || document.getElementById('prof-nombre-completo')?.value || AuthManager.getUser()?.nombre || '';
        }
        this.renderTarjetasGuardadas();
    },

    async guardarNuevaTarjeta() {
        const user = AuthManager.getUser();
        const numeroCuenta = document.getElementById('prof-banco-cuenta-raw')?.value || user?.numeroCuenta || this.currentAccount;
        const tarjeta = (document.getElementById('recarga-tarjeta')?.value || '').replace(/\D/g, '');
        const titular = (document.getElementById('recarga-titular')?.value || '').trim();
        const vencimiento = (document.getElementById('recarga-vencimiento')?.value || '').trim();
        const alias = (document.getElementById('recarga-alias')?.value || '').trim();
        const btn = document.getElementById('btn-guardar-tarjeta');

        if (!numeroCuenta) {
            this.showToast('No se encontró tu número de cuenta bancaria.', 'error');
            return;
        }
        if (!/^\d{16}$/.test(tarjeta)) {
            this.showToast('El número de tarjeta debe contener exactamente 16 dígitos.', 'error');
            document.getElementById('recarga-tarjeta')?.focus();
            return;
        }
        if (titular.length < 3) {
            this.showToast('No se encontró el nombre del titular de la cuenta.', 'error');
            return;
        }
        const validacionFecha = this.validarFechaVencimientoTarjeta(vencimiento);
        if (!validacionFecha.valida) {
            this.showToast(validacionFecha.mensaje, 'error');
            document.getElementById('recarga-vencimiento')?.focus();
            return;
        }

        if (btn) {
            btn.disabled = true;
            btn.innerText = 'Guardando...';
        }
        try {
            const guardada = await ApiService.guardarTarjeta(numeroCuenta, {
                numeroTarjeta: tarjeta,
                nombreTitular: titular,
                fechaVencimiento: vencimiento,
                alias: alias || null
            });
            document.getElementById('recarga-tarjeta').value = '';
            document.getElementById('recarga-vencimiento').value = '';
            if (document.getElementById('recarga-alias')) document.getElementById('recarga-alias').value = '';
            this.showToast(`Tarjeta ${guardada.marca} •••• ${guardada.ultimos4} guardada correctamente.`, 'success');
            await this.cargarTarjetasGuardadas(guardada.id);
        } catch (err) {
            this.showToast(err.message || 'No se pudo guardar la tarjeta.', 'error');
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerText = 'Guardar Tarjeta';
            }
        }
    },

    async eliminarTarjetaGuardada(tarjetaId, event) {
        if (event) event.stopPropagation();
        const user = AuthManager.getUser();
        const numeroCuenta = document.getElementById('prof-banco-cuenta-raw')?.value || user?.numeroCuenta || this.currentAccount;
        if (!numeroCuenta || !tarjetaId) return;
        try {
            await ApiService.eliminarTarjeta(numeroCuenta, tarjetaId);
            if (this._tarjetaSeleccionadaId === tarjetaId) {
                this._tarjetaSeleccionadaId = null;
            }
            this.showToast('Tarjeta eliminada de tu cuenta.', 'info');
            await this.cargarTarjetasGuardadas();
        } catch (err) {
            this.showToast(err.message || 'No se pudo eliminar la tarjeta.', 'error');
        }
    },

    setRecargaMonto(monto) {
        const input = document.getElementById('recarga-monto');
        if (input) {
            input.value = Number(monto).toFixed(2);
        }
    },

    validarFechaVencimientoTarjeta(vencimiento) {
        const valor = (vencimiento || '').trim();
        if (!/^\d{2}\/\d{2}$/.test(valor)) {
            return { valida: false, mensaje: 'Formato inválido: usa MM/AA (ej. 08/28).' };
        }
        const [mesStr, anioStr] = valor.split('/');
        const mes = parseInt(mesStr, 10);
        const anio = 2000 + parseInt(anioStr, 10);
        if (mes < 1 || mes > 12) {
            return { valida: false, mensaje: 'El mes de vencimiento debe estar entre 01 y 12.' };
        }
        const hoy = new Date();
        const anioActual = hoy.getFullYear();
        const mesActual = hoy.getMonth() + 1;
        if (anio < anioActual || (anio === anioActual && mes < mesActual)) {
            return { valida: false, mensaje: `La tarjeta está vencida. Ingresa un mes y año desde ${String(mesActual).padStart(2, '0')}/${String(anioActual).slice(-2)}.` };
        }
        if (anio > anioActual + 15) {
            return { valida: false, mensaje: `El año de vencimiento no puede ser mayor a ${anioActual + 15}.` };
        }
        return { valida: true, mensaje: '✓ Fecha vigente' };
    },

    bindRecargaInputs() {
        if (this._recargaInputsBound) return;
        const tarjetaInput = document.getElementById('recarga-tarjeta');
        const vencInput = document.getElementById('recarga-vencimiento');
        const cvvInput = document.getElementById('recarga-cvv');
        const vencMsg = document.getElementById('recarga-venc-msg');
        if (!tarjetaInput || !vencInput || !cvvInput) return;

        this._recargaInputsBound = true;
        tarjetaInput.addEventListener('input', () => {
            const digits = tarjetaInput.value.replace(/\D/g, '').slice(0, 16);
            tarjetaInput.value = digits.replace(/(\d{4})(?=\d)/g, '$1 ');
        });
        vencInput.addEventListener('input', () => {
            const digits = vencInput.value.replace(/\D/g, '').slice(0, 4);
            vencInput.value = digits.length > 2 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits;
            if (!vencMsg) return;
            if (digits.length === 0) {
                vencMsg.textContent = 'Mes 01–12 y año vigente';
                vencMsg.className = 'text-[10px] font-jakarta mt-1 text-slate-400';
                return;
            }
            if (digits.length >= 2) {
                const mes = parseInt(digits.slice(0, 2), 10);
                if (mes < 1 || mes > 12) {
                    vencMsg.textContent = '⚠️ Mes inválido (solo 01 a 12)';
                    vencMsg.className = 'text-[10px] font-jakarta font-bold mt-1 text-rose-600';
                    return;
                }
            }
            if (digits.length === 4) {
                const check = this.validarFechaVencimientoTarjeta(vencInput.value);
                vencMsg.textContent = check.valida ? check.mensaje : `⚠️ ${check.mensaje}`;
                vencMsg.className = check.valida
                    ? 'text-[10px] font-jakarta font-bold mt-1 text-emerald-600'
                    : 'text-[10px] font-jakarta font-bold mt-1 text-rose-600';
            } else {
                vencMsg.textContent = 'Completa MM/AA';
                vencMsg.className = 'text-[10px] font-jakarta mt-1 text-slate-400';
            }
        });
        cvvInput.addEventListener('input', () => {
            cvvInput.value = cvvInput.value.replace(/\D/g, '').slice(0, 4);
        });
    },

    async procesarRecargaSaldo() {
        const user = AuthManager.getUser();
        const numeroCuenta = document.getElementById('prof-banco-cuenta-raw')?.value || user?.numeroCuenta || this.currentAccount;
        const montoRaw = document.getElementById('recarga-monto')?.value;
        const cvv = (document.getElementById('recarga-cvv')?.value || '').replace(/\D/g, '');
        const btn = document.getElementById('btn-confirmar-recarga');
        const usandoTarjetaGuardada = this._tarjetaSeleccionadaId != null;

        const monto = parseFloat(montoRaw);
        if (!numeroCuenta) {
            this.showToast('No se encontró tu número de cuenta bancaria.', 'error');
            return;
        }
        if (isNaN(monto) || monto < 10 || monto > 50000) {
            this.showToast('Ingresa un monto válido entre $10.00 y $50,000.00 MXN.', 'error');
            document.getElementById('recarga-monto')?.focus();
            return;
        }

        const payload = {
            monto: Number(monto.toFixed(2)),
            cvv,
            correo: user?.correo || document.getElementById('prof-correo')?.value || null
        };

        if (usandoTarjetaGuardada) {
            payload.tarjetaId = this._tarjetaSeleccionadaId;
        } else {
            const tarjeta = (document.getElementById('recarga-tarjeta')?.value || '').replace(/\D/g, '');
            const titular = (document.getElementById('recarga-titular')?.value || '').trim();
            const vencimiento = (document.getElementById('recarga-vencimiento')?.value || '').trim();
            const alias = (document.getElementById('recarga-alias')?.value || '').trim();

            if (!/^\d{16}$/.test(tarjeta)) {
                this.showToast('El número de tarjeta debe contener exactamente 16 dígitos.', 'error');
                document.getElementById('recarga-tarjeta')?.focus();
                return;
            }
            if (titular.length < 3) {
                this.showToast('Ingresa el nombre del titular de la tarjeta.', 'error');
                return;
            }
            const validacionFecha = this.validarFechaVencimientoTarjeta(vencimiento);
            if (!validacionFecha.valida) {
                this.showToast(validacionFecha.mensaje, 'error');
                document.getElementById('recarga-vencimiento')?.focus();
                return;
            }
            payload.numeroTarjeta = tarjeta;
            payload.nombreTitular = titular;
            payload.fechaVencimiento = vencimiento;
            if (alias) payload.alias = alias;
        }

        if (!/^\d{3,4}$/.test(cvv)) {
            this.showToast('El CVV debe tener 3 o 4 dígitos numéricos.', 'error');
            document.getElementById('recarga-cvv')?.focus();
            return;
        }

        if (btn) {
            btn.disabled = true;
            btn.innerHTML = 'Procesando recarga...';
        }
        try {
            const resp = await ApiService.recargarSaldo(numeroCuenta, payload);

            const nuevoSaldo = Number(resp.nuevoSaldo != null ? resp.nuevoSaldo : monto);
            if (user) {
                user.saldo = nuevoSaldo;
            }
            const saldoEl = document.getElementById('prof-banco-saldo');
            if (saldoEl) {
                saldoEl.innerText = `$${nuevoSaldo.toFixed(2)} MXN`;
            }

            // Limpiar datos sensibles de tarjeta y refrescar lista de tarjetas guardadas
            document.getElementById('recarga-monto').value = '';
            document.getElementById('recarga-tarjeta').value = '';
            document.getElementById('recarga-vencimiento').value = '';
            document.getElementById('recarga-cvv').value = '';
            if (document.getElementById('recarga-alias')) document.getElementById('recarga-alias').value = '';
            await this.cargarTarjetasGuardadas();
            this.toggleRecargaSaldoPanel(false);

            this.showToast(
                resp.mensaje || `¡Recarga exitosa! Nuevo saldo: $${nuevoSaldo.toFixed(2)} MXN.`,
                'success'
            );
        } catch (err) {
            this.showToast(err.message || 'No se pudo completar la recarga de saldo.', 'error');
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = 'Confirmar Recarga ✦';
            }
        }
    },

    async openProfileModal(fromPurchase = false) {
        const user = AuthManager.getUser();
        const modal = document.getElementById('modal-perfil');
        if (!modal) return;

        if (fromPurchase) {
            this.showToast('Completa tu domicilio oficial para habilitar compras.', 'info');
        }

        modal.classList.remove('hidden');
        this.switchProfileView('form');
        this.toggleRecargaSaldoPanel(false);
        this.bindRecargaInputs();
        this._titularCuentaActual = '';
        if (document.getElementById('recarga-titular')) {
            document.getElementById('recarga-titular').value = '';
        }

        // Valores por defecto basados en sesión
        const numCuentaDefault = user?.numeroCuenta || this.currentAccount || '4000123456789012';
        const saldoDefault = user?.saldo != null ? user.saldo : 0.00;
        
        document.getElementById('prof-banco-cuenta').innerText = numCuentaDefault.replace(/(\d{4})/g, '$1 ').trim();
        document.getElementById('prof-banco-cuenta-raw').value = numCuentaDefault;
        document.getElementById('prof-banco-saldo').innerText = `$${Number(saldoDefault).toFixed(2)} MXN`;
        document.getElementById('prof-banco-clabe').innerText = '012180' + (numCuentaDefault.length >= 11 ? numCuentaDefault.slice(-11) : numCuentaDefault.padStart(11, '0')) + '5';

        // Inicializar datos del titular
        if (document.getElementById('prof-nombre-completo')) {
            document.getElementById('prof-nombre-completo').value = user?.nombre || 'Titular Registrado';
        }
        if (document.getElementById('prof-correo')) {
            document.getElementById('prof-correo').value = user?.correo || '';
        }

        if (user && user.correo) {
            try {
                const cliente = await ApiService.consultarCliente(user.correo);
                if (cliente) {
                    // 1. Datos bancarios
                    const cuentas = cliente.cuentas || [];
                    const cuentaObj = cuentas.length > 0 ? cuentas[0] : null;
                    const numCuenta = (cuentaObj && cuentaObj.numeroCuenta) ? cuentaObj.numeroCuenta : numCuentaDefault;
                    const saldo = cuentaObj && cuentaObj.saldo != null ? cuentaObj.saldo : saldoDefault;
                    const estatus = cuentaObj && cuentaObj.estatus ? cuentaObj.estatus : 'ACTIVA';

                    document.getElementById('prof-banco-cuenta').innerText = numCuenta.replace(/(\d{4})/g, '$1 ').trim();
                    document.getElementById('prof-banco-cuenta-raw').value = numCuenta;
                    document.getElementById('prof-banco-saldo').innerText = `$${Number(saldo).toFixed(2)} MXN`;
                    document.getElementById('prof-banco-estatus').innerText = `● ${estatus}`;
                    document.getElementById('prof-banco-clabe').innerText = '012180' + (numCuenta.length >= 11 ? numCuenta.slice(-11) : numCuenta.padStart(11, '0')) + '5';

                    document.getElementById('prof-empresa').value = cliente.empresa || '';
                    document.getElementById('prof-ingreso').value = cliente.ingresoMensual != null ? cliente.ingresoMensual : '';

                    // 2. Identidad oficial y fiscal (KYC) - Protegidos por Ley
                    const nombreComp = [cliente.nombre, cliente.segundoNombre, cliente.apellidoPaterno, cliente.apellidoMaterno]
                        .filter(v => v && String(v).trim())
                        .join(' ')
                        .trim();
                    this._titularCuentaActual = nombreComp || user.nombre || 'Titular Registrado';
                    if (document.getElementById('prof-nombre-completo')) {
                        document.getElementById('prof-nombre-completo').value = this._titularCuentaActual;
                    }
                    if (document.getElementById('recarga-titular')) {
                        document.getElementById('recarga-titular').value = this._titularCuentaActual;
                    }
                    if (user) {
                        user.saldo = Number(saldo);
                        user.numeroCuenta = numCuenta;
                    }
                    if (document.getElementById('prof-correo')) {
                        document.getElementById('prof-correo').value = cliente.correoElectronico || user.correo || '';
                    }
                    document.getElementById('prof-rfc').value = cliente.rfc || '';
                    document.getElementById('prof-curp').value = cliente.curp || '';
                    document.getElementById('prof-nacimiento').value = cliente.fechaNacimiento || '';
                    document.getElementById('prof-sexo').value = cliente.sexo || 'Femenino';
                    document.getElementById('prof-nacionalidad').value = cliente.nacionalidad || 'Mexicana';
                    if (cliente.estadoCivil) document.getElementById('prof-estado-civil').value = cliente.estadoCivil;

                    // 3. Domicilio Oficial de Facturación
                    const dom = cliente.domicilio || {};
                    const esMock = dom.calle === 'Av. Paseo de la Reforma' && dom.numeroExterior === '100';
                    document.getElementById('prof-calle').value = esMock ? '' : (dom.calle || '');
                    document.getElementById('prof-num-ext').value = esMock ? '' : (dom.numeroExterior || '');
                    document.getElementById('prof-num-int').value = esMock ? '' : (dom.numeroInterior || '');
                    document.getElementById('prof-colonia').value = esMock ? '' : (dom.colonia || '');
                    document.getElementById('prof-municipio').value = esMock ? '' : (dom.municipio || '');
                    document.getElementById('prof-estado').value = esMock ? '' : (dom.estado || '');
                    document.getElementById('prof-cp').value = esMock ? '' : (dom.codigoPostal || '');
                    document.getElementById('prof-pais').value = dom.pais || 'Mexico';

                    // 4. Contacto y Ocupación
                    document.getElementById('prof-tel').value = cliente.telefonoMovil === '5512345678' ? '' : (cliente.telefonoMovil || '');
                    document.getElementById('prof-tel-alt').value = cliente.telefonoAlternativo || '';
                    document.getElementById('prof-ocupacion').value = cliente.ocupacion === 'Profesionista' ? '' : (cliente.ocupacion || '');
                }
            } catch (_) {}
        }
        this.syncFormToJson();
    },

    closeProfileModal() {
        document.getElementById('modal-perfil')?.classList.add('hidden');
    },

    switchProfileView(view) {
        const btnForm = document.getElementById('prof-tab-btn-form');
        const btnJson = document.getElementById('prof-tab-btn-json');
        const formView = document.getElementById('form-perfil');
        const jsonView = document.getElementById('prof-view-json');

        if (view === 'form') {
            btnForm.className = 'px-3.5 py-1.5 rounded-full text-xs font-bold bg-violet-100 text-violet-800 border border-violet-200/80 transition';
            btnJson.className = 'px-3.5 py-1.5 rounded-full text-xs font-bold text-slate-500 hover:text-slate-800 border border-transparent transition';
            formView.classList.remove('hidden');
            jsonView.classList.add('hidden');
        } else {
            this.syncFormToJson();
            btnJson.className = 'px-3.5 py-1.5 rounded-full text-xs font-bold bg-violet-100 text-violet-800 border border-violet-200/80 transition';
            btnForm.className = 'px-3.5 py-1.5 rounded-full text-xs font-bold text-slate-500 hover:text-slate-800 border border-transparent transition';
            formView.classList.add('hidden');
            jsonView.classList.remove('hidden');
        }
    },

    syncFormToJson() {
        const user = AuthManager.getUser() || {};
        const numCuenta = document.getElementById('prof-banco-cuenta-raw')?.value || user.numeroCuenta || '4000123456789012';
        const saldoText = document.getElementById('prof-banco-saldo')?.innerText?.replace(/[^0-9.]/g, '') || user.saldo || 10000;
        const saldo = parseFloat(saldoText) || 0;
        const clabe = document.getElementById('prof-banco-clabe')?.innerText || ('012180' + numCuenta.slice(-11) + '5');

        const payload = {
            _avisoRegulatorio: "Los campos marcados con [PROTEGIDO_NO_EDITABLE] son inmutables por reglas CNBV, SAT y RENAPO.",
            identidadOficialKYC: {
                nombreCompleto: (document.getElementById('prof-nombre-completo')?.value || user.nombre || 'Titular Registrado') + ' [PROTEGIDO_NO_EDITABLE]',
                correoElectronico: (document.getElementById('prof-correo')?.value || user.correo || '') + ' [PROTEGIDO_NO_EDITABLE]',
                rfc: (document.getElementById('prof-rfc')?.value || '') + ' [PROTEGIDO_SAT_NO_EDITABLE]',
                curp: (document.getElementById('prof-curp')?.value || '') + ' [PROTEGIDO_RENAPO_NO_EDITABLE]',
                fechaNacimiento: (document.getElementById('prof-nacimiento')?.value || '') + ' [PROTEGIDO_INE_NO_EDITABLE]',
                sexo: (document.getElementById('prof-sexo')?.value || 'Femenino') + ' [PROTEGIDO_NO_EDITABLE]',
                nacionalidad: (document.getElementById('prof-nacionalidad')?.value || 'Mexicana') + ' [PROTEGIDO_NO_EDITABLE]',
                estadoCivil: document.getElementById('prof-estado-civil')?.value || 'Soltero'
            },
            datosBancarios: {
                numeroCuenta: numCuenta + ' [PROTEGIDO_BANCO_NO_EDITABLE]',
                saldoDisponible: saldo,
                clabeInterbancaria: clabe + ' [PROTEGIDO_SPEI_NO_EDITABLE]',
                estatusCuenta: document.getElementById('prof-banco-estatus')?.innerText?.replace(/[^A-Z]/g, '') || 'ACTIVA',
                tipoCuenta: 'Débito Digital Maestra'
            },
            empleoYFinanzas: {
                empresa: document.getElementById('prof-empresa')?.value.trim() || '',
                ingresoMensual: parseFloat(document.getElementById('prof-ingreso')?.value) || null
            },
            contactoYTitular: {
                telefonoMovil: document.getElementById('prof-tel')?.value.trim() || '',
                telefonoAlternativo: document.getElementById('prof-tel-alt')?.value.trim() || null,
                ocupacion: document.getElementById('prof-ocupacion')?.value.trim() || ''
            },
            domicilioOficialFacturacion: {
                calle: document.getElementById('prof-calle')?.value.trim() || '',
                numeroExterior: document.getElementById('prof-num-ext')?.value.trim() || '',
                numeroInterior: document.getElementById('prof-num-int')?.value.trim() || null,
                colonia: document.getElementById('prof-colonia')?.value.trim() || '',
                municipio: document.getElementById('prof-municipio')?.value.trim() || '',
                estado: document.getElementById('prof-estado')?.value.trim() || '',
                codigoPostal: document.getElementById('prof-cp')?.value.trim() || '',
                pais: document.getElementById('prof-pais')?.value.trim() || 'Mexico'
            }
        };

        const editor = document.getElementById('prof-json-editor');
        if (editor) {
            editor.value = JSON.stringify(payload, null, 2);
        }
    },

    syncJsonToForm() {
        const editor = document.getElementById('prof-json-editor');
        if (!editor) return;
        try {
            const data = JSON.parse(editor.value);
            
            // Domicilio Oficial (campos editables)
            const dom = data.domicilioOficialFacturacion || data.domicilioOficial || data.domicilio || {};
            if (dom.calle !== undefined) document.getElementById('prof-calle').value = dom.calle;
            if (dom.numeroExterior !== undefined) document.getElementById('prof-num-ext').value = dom.numeroExterior;
            if (dom.numeroInterior !== undefined) document.getElementById('prof-num-int').value = dom.numeroInterior || '';
            if (dom.colonia !== undefined) document.getElementById('prof-colonia').value = dom.colonia;
            if (dom.municipio !== undefined) document.getElementById('prof-municipio').value = dom.municipio;
            if (dom.estado !== undefined) document.getElementById('prof-estado').value = dom.estado;
            if (dom.codigoPostal !== undefined) document.getElementById('prof-cp').value = dom.codigoPostal;
            if (dom.pais !== undefined) document.getElementById('prof-pais').value = dom.pais;

            // Estado Civil (único campo editable de identidad)
            const kyc = data.identidadFiscalKYC || data.identidadFiscal || data;
            if (kyc.estadoCivil) document.getElementById('prof-estado-civil').value = kyc.estadoCivil;

            // Empleo (editable)
            const emp = data.empleoYFinanzas || data.empleo || data;
            if (emp.empresa !== undefined) document.getElementById('prof-empresa').value = emp.empresa;
            if (emp.ingresoMensual != null) document.getElementById('prof-ingreso').value = emp.ingresoMensual;

            // Contacto (editable)
            const con = data.contactoYTitular || data.contacto || data;
            if (con.telefonoMovil !== undefined) document.getElementById('prof-tel').value = con.telefonoMovil;
            if (con.telefonoAlternativo !== undefined) document.getElementById('prof-tel-alt').value = con.telefonoAlternativo || '';
            if (con.ocupacion !== undefined) document.getElementById('prof-ocupacion').value = con.ocupacion;

            // Regla: Los campos protegidos (CURP, RFC, Cuenta, CLABE, Saldo, Nacimiento, Nombre) se preservan
            this.switchProfileView('form');
            this.showToast('✦ Campos editables actualizados. Los campos protegidos por CNBV/SAT se mantuvieron bloqueados.', 'info');
        } catch (e) {
            this.showToast('El JSON ingresado no es válido: ' + e.message, 'error');
        }
    },

    async saveProfileFromJson() {
        const editor = document.getElementById('prof-json-editor');
        if (!editor) return;
        try {
            const data = JSON.parse(editor.value);
            const user = AuthManager.getUser() || {};
            
            const dom = data.domicilioOficialFacturacion || data.domicilioOficial || data.domicilio || {};
            const kyc = data.identidadFiscalKYC || data.identidadFiscal || {};
            const emp = data.empleoYFinanzas || data.empleo || {};
            const con = data.contactoYTitular || data.contacto || {};

            const calle = dom.calle || document.getElementById('prof-calle').value.trim();
            const numExt = dom.numeroExterior || document.getElementById('prof-num-ext').value.trim();
            const colonia = dom.colonia || document.getElementById('prof-colonia').value.trim();
            const municipio = dom.municipio || document.getElementById('prof-municipio').value.trim();
            const estado = dom.estado || document.getElementById('prof-estado').value.trim();
            const cp = dom.codigoPostal || document.getElementById('prof-cp').value.trim();
            const pais = dom.pais || document.getElementById('prof-pais').value.trim() || 'Mexico';

            const tel = con.telefonoMovil || document.getElementById('prof-tel').value.trim();
            const ocupacion = con.ocupacion || document.getElementById('prof-ocupacion').value.trim();

            if (!calle || !numExt || !colonia || !municipio || !estado || !cp) {
                this.showToast('El JSON debe contener los campos obligatorios del domicilio', 'error');
                return;
            }

            const payload = {
                correoElectronico: user.correo,
                telefonoMovil: tel,
                telefonoAlternativo: con.telefonoAlternativo || null,
                ocupacion: ocupacion,
                estadoCivil: kyc.estadoCivil || document.getElementById('prof-estado-civil').value,
                empresa: emp.empresa || null,
                ingresoMensual: (emp.ingresoMensual != null && !isNaN(Number(emp.ingresoMensual))) ? Number(emp.ingresoMensual) : null,
                domicilio: {
                    calle: calle,
                    numeroExterior: numExt,
                    numeroInterior: dom.numeroInterior || null,
                    colonia: colonia,
                    municipio: municipio,
                    estado: estado,
                    codigoPostal: cp,
                    pais: pais
                }
            };

            const rfcOficial = document.getElementById('prof-rfc')?.value.trim();
            const curpOficial = document.getElementById('prof-curp')?.value.trim();
            if (rfcOficial) payload.rfc = rfcOficial;
            if (curpOficial) payload.curp = curpOficial;

            await this.processProfileSave(payload);
        } catch (e) {
            this.showToast('Error en formato JSON: ' + e.message, 'error');
        }
    },

    async processProfileSave(payload) {
        const btn = document.getElementById('btn-save-profile');
        if (btn) {
            btn.disabled = true;
            btn.innerHTML = 'Guardando...';
        }

        try {
            await ApiService.patchCliente(payload);
            AuthManager.setProfileCompleted(true);
            this.showToast('✦ ¡Domicilio y perfil guardados con éxito! Pagos habilitados.', 'success');
            this.closeProfileModal();
        } catch (err) {
            AppUI.showToast(err.message || 'Error al actualizar domicilio', 'error');
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = 'Guardar y Habilitar Pagos ✦';
            }
        }
    },

    // ==========================================
    // RECUPERACIÓN DE CONTRASEÑA CON GOOGLE AUTHENTICATOR (2FA)
    // ==========================================
    forgotPasswordState: {
        correo: '',
        totpSecret: '',
        tokenRecuperacion: ''
    },

    openForgotPasswordModal() {
        this.forgotPasswordState = { correo: '', totpSecret: '', tokenRecuperacion: '' };
        const modal = document.getElementById('modal-forgot-password');
        const emailInput = document.getElementById('forgot-email');
        const loginEmail = document.getElementById('login-email');
        if (emailInput) {
            emailInput.value = (loginEmail && loginEmail.value.trim()) ? loginEmail.value.trim() : '';
        }
        const feedback = document.getElementById('forgot-email-feedback');
        if (feedback) feedback.innerHTML = '';
        const panel2fa = document.getElementById('forgot-2fa-panel');
        if (panel2fa) panel2fa.classList.add('hidden');
        const step1 = document.getElementById('forgot-step-1');
        if (step1) step1.classList.remove('hidden');
        const step2 = document.getElementById('forgot-step-2');
        if (step2) step2.classList.add('hidden');
        const codeInput = document.getElementById('forgot-code-input');
        if (codeInput) codeInput.value = '';
        const newPass = document.getElementById('forgot-new-password');
        if (newPass) newPass.value = '';
        const confirmPass = document.getElementById('forgot-confirm-password');
        if (confirmPass) confirmPass.value = '';

        if (modal) modal.classList.remove('hidden');
    },

    closeForgotPasswordModal() {
        const modal = document.getElementById('modal-forgot-password');
        if (modal) modal.classList.add('hidden');
    },

    async handleForgotRequest2FA() {
        const emailInput = document.getElementById('forgot-email');
        const feedback = document.getElementById('forgot-email-feedback');
        const btn = document.getElementById('btn-forgot-request-2fa');
        const correo = emailInput ? emailInput.value.trim() : '';

        if (!correo) {
            this.showToast('Ingresa tu correo electrónico', 'error');
            if (feedback) feedback.innerHTML = '<span class="text-rose-600 font-semibold">⚠️ Por favor ingresa tu correo electrónico</span>';
            return;
        }

        btn.disabled = true;
        btn.innerHTML = 'Generando 2FA...';
        if (feedback) feedback.innerHTML = '<span class="text-purple-600">Verificando cuenta y generando clave 2FA...</span>';

        try {
            const res = await ApiService.solicitarRecuperacionPassword(correo);
            this.forgotPasswordState.correo = res.correo || correo;
            this.forgotPasswordState.totpSecret = res.totpSecret || '';

            // Renderizado de código QR de alta resolución con biblioteca local qrcodejs o fallback
            const qrContainer = document.getElementById('forgot-qr-container');
            const qrImg = document.getElementById('forgot-qr-img');
            const otpUri = res.totpUri || `otpauth://totp/BancoIntegrador:${encodeURIComponent(correo)}?secret=${res.totpSecret}&issuer=BancoIntegrador`;

            if (typeof QRCode !== 'undefined' && qrContainer) {
                qrContainer.innerHTML = '';
                // Se genera la matriz QR fuera del DOM y se dibuja manualmente con
                // tamaño de módulo ENTERO (sin difuminado) y zona blanca de 4 módulos,
                // requisitos que el escáner de Google Authenticator exige.
                const tmp = document.createElement('div');
                const qrGen = new QRCode(tmp, {
                    text: otpUri,
                    width: 256,
                    height: 256,
                    correctLevel: QRCode.CorrectLevel.L
                });
                const model = qrGen._oQRCode;
                if (model) {
                    const count = model.getModuleCount();
                    const quiet = 4;
                    const scale = Math.max(5, Math.floor(260 / (count + quiet * 2)));
                    const size = (count + quiet * 2) * scale;
                    const canvas = document.createElement('canvas');
                    canvas.width = size;
                    canvas.height = size;
                    canvas.style.width = size + 'px';
                    canvas.style.height = size + 'px';
                    canvas.style.imageRendering = 'pixelated';
                    const ctx = canvas.getContext('2d');
                    ctx.imageSmoothingEnabled = false;
                    ctx.fillStyle = '#ffffff';
                    ctx.fillRect(0, 0, size, size);
                    ctx.fillStyle = '#000000';
                    for (let r = 0; r < count; r++) {
                        for (let c = 0; c < count; c++) {
                            if (model.isDark(r, c)) {
                                ctx.fillRect((c + quiet) * scale, (r + quiet) * scale, scale, scale);
                            }
                        }
                    }
                    qrContainer.appendChild(canvas);
                } else {
                    qrContainer.appendChild(tmp);
                }
            } else if (qrImg && res.totpQrUrl) {
                qrImg.src = res.totpQrUrl;
            }

            const panel2fa = document.getElementById('forgot-2fa-panel');
            if (panel2fa) panel2fa.classList.remove('hidden');
            if (feedback) {
                feedback.innerHTML = `<span class="text-emerald-600 font-bold">✓ 2FA generado. ${res.codigoEnviadoCorreo ? 'Código enviado también a tu correo.' : 'Listo para escanear en Google Authenticator.'}</span>`;
            }
            this.showToast('✦ 2FA generado. Abre Google Authenticator o revisa tu correo.', 'success');
            const codeInput = document.getElementById('forgot-code-input');
            if (codeInput) {
                codeInput.value = '';
                codeInput.focus();
            }
        } catch (err) {
            if (feedback) feedback.innerHTML = `<span class="text-rose-600 font-semibold">⚠️ ${err.message}</span>`;
            this.showToast(err.message, 'error');
        } finally {
            btn.disabled = false;
            btn.innerHTML = 'Reenviar 2FA ✦';
        }
    },

    copyForgotSecret() {
        const secret = this.forgotPasswordState.totpSecret;
        if (!secret) return;
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(secret).then(() => {
                this.showToast('✦ Clave secreta copiada al portapapeles', 'success');
            }).catch(() => {
                this.showToast('Clave: ' + secret, 'info');
            });
        } else {
            this.showToast('Clave: ' + secret, 'info');
        }
    },

    async handleForgotVerify2FA() {
        const codeInput = document.getElementById('forgot-code-input');
        const codigo = codeInput ? codeInput.value.trim() : '';
        const correo = this.forgotPasswordState.correo;
        const btn = document.getElementById('btn-forgot-verify-code');

        if (!codigo || codigo.length !== 6 || !/^\d{6}$/.test(codigo)) {
            this.showToast('Ingresa un código numérico válido de 6 dígitos', 'error');
            return;
        }

        btn.disabled = true;
        btn.innerHTML = 'Verificando...';

        try {
            const res = await ApiService.verificar2FARecuperacion(correo, codigo);
            if (res && res.valido && res.tokenRecuperacion) {
                this.forgotPasswordState.tokenRecuperacion = res.tokenRecuperacion;
                this.showToast('✦ Código 2FA verificado correctamente', 'success');
                const step1 = document.getElementById('forgot-step-1');
                const step2 = document.getElementById('forgot-step-2');
                if (step1) step1.classList.add('hidden');
                if (step2) step2.classList.remove('hidden');
                const newPass = document.getElementById('forgot-new-password');
                if (newPass) newPass.focus();
            } else {
                throw new Error(res.mensaje || 'Código de verificación inválido');
            }
        } catch (err) {
            this.showToast(err.message || 'Código 2FA incorrecto o expirado', 'error');
        } finally {
            btn.disabled = false;
            btn.innerHTML = 'Verificar Código 2FA ✦';
        }
    },

    async handleForgotChangePassword() {
        const newPassEl = document.getElementById('forgot-new-password');
        const confirmPassEl = document.getElementById('forgot-confirm-password');
        const newPass = newPassEl ? newPassEl.value : '';
        const confirmPass = confirmPassEl ? confirmPassEl.value : '';
        const correo = this.forgotPasswordState.correo;
        const token = this.forgotPasswordState.tokenRecuperacion;
        const btn = document.getElementById('btn-forgot-submit-new-pass');

        if (!newPass || newPass.length < 6) {
            this.showToast('La nueva contraseña debe tener al menos 6 caracteres', 'error');
            return;
        }
        if (newPass.length > 50) {
            this.showToast('La nueva contraseña no debe superar los 50 caracteres', 'error');
            return;
        }
        if (newPass !== confirmPass) {
            this.showToast('Las contraseñas ingresadas no coinciden', 'error');
            return;
        }
        if (!token) {
            this.showToast('Sesión de recuperación inválida. Inicia de nuevo el proceso.', 'error');
            return;
        }

        btn.disabled = true;
        btn.innerHTML = 'Actualizando contraseña...';

        try {
            const res = await ApiService.cambiarPasswordRecuperacion(correo, token, newPass);
            this.showToast(res.mensaje || '¡Contraseña actualizada exitosamente!', 'success');
            this.closeForgotPasswordModal();
            // Llenar en formulario login para conveniencia
            const loginEmail = document.getElementById('login-email');
            const loginPass = document.getElementById('login-password');
            if (loginEmail) loginEmail.value = correo;
            if (loginPass) {
                loginPass.value = '';
                loginPass.focus();
            }
        } catch (err) {
            this.showToast(err.message || 'Error al cambiar la contraseña', 'error');
        } finally {
            btn.disabled = false;
            btn.innerHTML = 'Actualizar Contraseña ✦';
        }
    },

    // ==========================================
    // VISIBILIDAD DE CONTRASEÑA Y MEDIDOR DINÁMICO
    // ==========================================
    SVG_EYE: `<svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/><path stroke-linecap="round" stroke-linejoin="round" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"/></svg>`,
    SVG_EYE_SLASH: `<svg class="w-4 h-4 pointer-events-none" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="M3.98 8.223A10.477 10.477 0 001.934 12C3.226 16.338 7.244 19.5 12 19.5c.993 0 1.953-.138 2.863-.395M6.228 6.228A10.45 10.45 0 0112 4.5c4.756 0 8.773 3.162 10.065 7.498a10.523 10.523 0 01-4.293 5.774M6.228 6.228L3 3m3.228 3.228l3.65 3.65m7.894 7.894L21 21m-3.228-3.228l-3.65-3.65m0 0a3 3 0 10-4.243-4.243m4.242 4.242L9.88 9.88"/></svg>`,

    togglePasswordVisibility(inputId, btn) {
        const input = document.getElementById(inputId);
        if (!input) return;
        if (input.type === 'password') {
            input.type = 'text';
            if (btn) btn.innerHTML = AppUI.SVG_EYE_SLASH;
        } else {
            input.type = 'password';
            if (btn) btn.innerHTML = AppUI.SVG_EYE;
        }
    },

    bindPasswordStrength(inputId, containerId, barId, labelId, ruleLenId, ruleUpperId, ruleNumId) {
        const input = document.getElementById(inputId);
        const container = document.getElementById(containerId);
        const bar = document.getElementById(barId);
        const label = document.getElementById(labelId);
        const ruleLen = document.getElementById(ruleLenId);
        const ruleUpper = document.getElementById(ruleUpperId);
        const ruleNum = document.getElementById(ruleNumId);

        if (!input || !bar || !label) return;

        const evaluate = () => {
            const val = input.value || '';
            if (!val) {
                if (container) container.classList.add('hidden');
                bar.style.width = '0%';
                bar.className = 'h-full bg-slate-300 transition-all duration-300';
                label.innerText = 'Sin ingresar';
                label.className = 'font-mono text-slate-400';
                return;
            }

            if (container) container.classList.remove('hidden');

            const hasLen = val.length >= 6;
            const hasUpper = /[A-Z]/.test(val);
            const hasNumOrSym = /[0-9\W_]/.test(val);

            // Regla 1: Mínimo 6 caracteres
            if (ruleLen) {
                ruleLen.className = hasLen
                    ? 'flex items-center space-x-1 text-emerald-600 font-bold transition-colors'
                    : 'flex items-center space-x-1 text-slate-400 transition-colors';
                const icon = ruleLen.querySelector('.rule-icon');
                if (icon) icon.innerText = hasLen ? '✓' : '✕';
            }

            // Regla 2: Al menos una mayúscula
            if (ruleUpper) {
                ruleUpper.className = hasUpper
                    ? 'flex items-center space-x-1 text-emerald-600 font-bold transition-colors'
                    : 'flex items-center space-x-1 text-slate-400 transition-colors';
                const icon = ruleUpper.querySelector('.rule-icon');
                if (icon) icon.innerText = hasUpper ? '✓' : '✕';
            }

            // Regla 3: Un número o símbolo
            if (ruleNum) {
                ruleNum.className = hasNumOrSym
                    ? 'flex items-center space-x-1 text-emerald-600 font-bold transition-colors'
                    : 'flex items-center space-x-1 text-slate-400 transition-colors';
                const icon = ruleNum.querySelector('.rule-icon');
                if (icon) icon.innerText = hasNumOrSym ? '✓' : '✕';
            }

            const score = (hasLen ? 1 : 0) + (hasUpper ? 1 : 0) + (hasNumOrSym ? 1 : 0);

            if (score <= 1) {
                bar.style.width = '33%';
                bar.className = 'h-full bg-rose-500 transition-all duration-300';
                label.innerText = 'Débil';
                label.className = 'font-mono text-rose-600 font-bold';
            } else if (score === 2) {
                bar.style.width = '66%';
                bar.className = 'h-full bg-amber-500 transition-all duration-300';
                label.innerText = 'Media';
                label.className = 'font-mono text-amber-600 font-bold';
            } else {
                bar.style.width = '100%';
                bar.className = 'h-full bg-emerald-500 transition-all duration-300';
                label.innerText = 'Fuerte';
                label.className = 'font-mono text-emerald-600 font-bold';
            }
        };

        input.addEventListener('input', evaluate);
    },

    // ==========================================
    // DESCARGA DIRECTA DE COMPROBANTE EN PDF Y COMPARTIR
    // ==========================================
    _pdfEscape(text) {
        const cleaned = String(text ?? '')
            .replace(/[✓✔]/g, 'OK')
            .replace(/[✕✖]/g, 'X')
            .replace(/[✦✧•]/g, '*')
            .replace(/[\u2013\u2014]/g, '-')
            .replace(/[\r\n]+/g, ' ');
        let out = '';
        for (let i = 0; i < cleaned.length; i++) {
            const code = cleaned.charCodeAt(i);
            if (code === 0x5C) out += '\\\\';
            else if (code === 0x28) out += '\\(';
            else if (code === 0x29) out += '\\)';
            else if (code >= 0x20 && code <= 0x7E) out += cleaned[i];
            else if (code >= 0xA0 && code <= 0xFF) out += '\\' + code.toString(8).padStart(3, '0');
            else out += ' ';
        }
        return out;
    },

    _wrapPdfText(text, maxChars) {
        const words = String(text ?? '').replace(/\s+/g, ' ').trim().split(' ').filter(Boolean);
        if (!words.length) return ['N/A'];
        const lines = [];
        let current = '';
        for (const word of words) {
            if (!current) {
                if (word.length <= maxChars) current = word;
                else {
                    for (let i = 0; i < word.length; i += maxChars) lines.push(word.slice(i, i + maxChars));
                }
            } else if ((current.length + 1 + word.length) <= maxChars) {
                current += ' ' + word;
            } else {
                lines.push(current);
                if (word.length <= maxChars) current = word;
                else {
                    current = '';
                    for (let i = 0; i < word.length; i += maxChars) lines.push(word.slice(i, i + maxChars));
                }
            }
        }
        if (current) lines.push(current);
        return lines;
    },

    buildReceiptPdfBytes(data) {
        const cmds = [];
        const add = (s) => cmds.push(s);
        const textAt = (font, size, x, y, r, g, b, str) => {
            add(`BT /${font} ${size} Tf ${r} ${g} ${b} rg 1 0 0 1 ${x.toFixed(2)} ${y.toFixed(2)} Tm (${this._pdfEscape(str)}) Tj ET`);
        };
        const rectFill = (x, y, w, h, r, g, b) => {
            add(`${r} ${g} ${b} rg ${x.toFixed(2)} ${y.toFixed(2)} ${w.toFixed(2)} ${h.toFixed(2)} re f`);
        };
        const rectStroke = (x, y, w, h, r, g, b, lw = 0.75) => {
            add(`${lw} w ${r} ${g} ${b} RG ${x.toFixed(2)} ${y.toFixed(2)} ${w.toFixed(2)} ${h.toFixed(2)} re S`);
        };
        const lineDraw = (x1, y1, x2, y2, r, g, b, lw = 0.6) => {
            add(`${lw} w ${r} ${g} ${b} RG ${x1.toFixed(2)} ${y1.toFixed(2)} m ${x2.toFixed(2)} ${y2.toFixed(2)} l S`);
        };

        // Fondo de tarjeta (A4: 595 x 842 pt)
        rectFill(42, 48, 511, 752, 1, 1, 1);
        rectStroke(42, 48, 511, 752, 0.85, 0.80, 0.96, 1.2);

        // Encabezado morado
        rectFill(42, 728, 511, 72, 0.43, 0.16, 0.85);
        textAt('F2', 16, 62, 772, 1, 1, 1, 'GESTOPAGO / BANCO INTEGRADOR');
        textAt('F1', 10, 62, 754, 0.93, 0.89, 1, 'Comprobante Digital Oficial de Pago de Servicios');
        textAt('F3', 9, 62, 739, 0.88, 0.84, 1, `Folio: ${data.folio}`);

        // Banda de estatus
        const sr = data.isSuccess ? [0.92, 0.99, 0.96] : [1.0, 0.94, 0.95];
        const sc = data.isSuccess ? [0.02, 0.59, 0.41] : [0.86, 0.15, 0.24];
        rectFill(62, 686, 471, 28, sr[0], sr[1], sr[2]);
        rectStroke(62, 686, 471, 28, sc[0], sc[1], sc[2], 0.9);
        const statusTitle = data.isSuccess
            ? 'PAGO EXITOSO / APROBADO (ESTATUS 00)'
            : `TRANSACCION NO EXITOSA (${data.estatus})`;
        textAt('F2', 11, 74, 696, sc[0], sc[1], sc[2], statusTitle);

        let y = 666;
        if (!data.isSuccess && data.razon) {
            const errLines = this._wrapPdfText(data.razon, 72);
            const boxH = 34 + errLines.length * 13;
            rectFill(62, y - boxH + 14, 471, boxH, 1.0, 0.95, 0.95);
            rectStroke(62, y - boxH + 14, 471, boxH, 0.95, 0.72, 0.75, 0.8);
            textAt('F2', 9.5, 72, y - 2, 0.65, 0.08, 0.18, 'Razon del fallo:');
            let ey = y - 16;
            for (const ln of errLines) {
                textAt('F1', 9.5, 72, ey, 0.53, 0.07, 0.15, ln);
                ey -= 13;
            }
            textAt('F1', 8.2, 72, ey, 0.72, 0.12, 0.20, '* Tu saldo bancario permanece intacto. No se ha realizado ningun cobro.');
            y -= boxH + 12;
        }

        const rows = [
            ['Folio Transacción:', data.folio, 'F3'],
            ['Estatus:', data.estatus, 'F2'],
            ['No. de Autorización:', data.aut, 'F3'],
            ['No. de Verificación:', data.verif, 'F3'],
            ['Servicio:', data.srv, 'F2'],
            ['Producto:', data.prod, 'F2'],
            ['Código UPC:', data.upc, 'F3'],
            ['Mensaje Operación:', data.mensajeDetalle, 'F1'],
            ['Referencia:', data.ref, 'F3'],
            ['Cuenta debitada:', data.cta, 'F3'],
            [data.montoLabel, data.monto, 'F2'],
            [data.saldoLabel, data.nuevoSaldo, 'F2'],
            ['Fecha / Hora:', data.fecha, 'F3']
        ];

        for (let i = 0; i < rows.length; i++) {
            const [label, val, valFont] = rows[i];
            const wrapped = this._wrapPdfText(val || 'N/A', 46);
            const rowH = Math.max(20, wrapped.length * 13 + 8);
            if (i % 2 === 0) {
                rectFill(62, y - rowH + 12, 471, rowH, 0.98, 0.97, 1.0);
            }
            textAt('F1', 9.5, 70, y - 2, 0.39, 0.45, 0.55, label);
            let vy = y - 2;
            const isTotal = i === 10;
            const vc = isTotal ? sc : [0.06, 0.09, 0.16];
            for (const line of wrapped) {
                textAt(valFont, isTotal ? 10.5 : 9.5, 220, vy, vc[0], vc[1], vc[2], line);
                vy -= 13;
            }
            lineDraw(62, y - rowH + 12, 533, y - rowH + 12, 0.93, 0.92, 0.97, 0.5);
            y -= rowH;
            if (y < 145) break;
        }

        y -= 10;
        textAt('F2', 8.5, 62, y, 0.35, 0.38, 0.48, 'ACLARACIONES Y RECLAMOS:');
        y -= 13;
        const leyLines = this._wrapPdfText(data.leyenda || 'Soporte oficial GestoPago al 800-GESTOPAGO.', 84);
        for (const ln of leyLines.slice(0, 4)) {
            textAt('F1', 8.5, 62, y, 0.40, 0.45, 0.53, ln);
            y -= 11;
        }
        lineDraw(62, 84, 533, 84, 0.88, 0.85, 0.95, 0.7);
        textAt('F1', 8, 62, 68, 0.52, 0.55, 0.64, 'Este comprobante digital certifica la operacion registrada en la plataforma bancaria GestoPago.');

        const streamStr = cmds.join('\n');
        const objects = [
            '1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n',
            '2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n',
            '3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R /F2 6 0 R /F3 7 0 R >> >> >>\nendobj\n',
            `4 0 obj\n<< /Length ${streamStr.length} >>\nstream\n${streamStr}\nendstream\nendobj\n`,
            '5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n',
            '6 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\nendobj\n',
            '7 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier-Bold /Encoding /WinAnsiEncoding >>\nendobj\n'
        ];

        let pdf = '%PDF-1.4\n';
        const offsets = [0];
        for (const obj of objects) {
            offsets.push(pdf.length);
            pdf += obj;
        }
        const xrefStart = pdf.length;
        pdf += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
        for (let i = 1; i < offsets.length; i++) {
            pdf += `${String(offsets[i]).padStart(10, '0')} 00000 n \n`;
        }
        pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefStart}\n%%EOF`;

        const bytes = new Uint8Array(pdf.length);
        for (let i = 0; i < pdf.length; i++) {
            bytes[i] = pdf.charCodeAt(i) & 0xFF;
        }
        return bytes;
    },

    _collectReceiptFields() {
        const get = (id, def = '') => (document.getElementById(id)?.innerText || def).trim();
        const folio = get('receipt-folio', 'TX-COMPROBANTE');
        const estatus = get('receipt-estatus', 'EXITOSA');
        const isSuccess = !estatus.includes('-1') && !estatus.toUpperCase().includes('RECHAZADA');
        return {
            folio,
            estatus,
            isSuccess,
            razon: get('receipt-error-reason', ''),
            aut: get('receipt-autorizacion', 'N/A'),
            verif: get('receipt-verificacion', 'N/A'),
            srv: get('receipt-servicio', 'Servicio'),
            prod: get('receipt-producto', 'Producto'),
            upc: get('receipt-upc', 'N/A'),
            mensajeDetalle: get('receipt-mensaje-detalle', ''),
            ref: get('receipt-referencia', 'N/A'),
            cta: get('receipt-cuenta', 'N/A'),
            montoLabel: get('receipt-monto-label', isSuccess ? 'Importe Pagado:' : 'Importe Solicitado:'),
            monto: get('receipt-monto', '$0.00 MXN'),
            saldoLabel: get('receipt-saldo-label', 'Nuevo Saldo:'),
            nuevoSaldo: get('receipt-nuevo-saldo', 'N/A'),
            fecha: get('receipt-fecha', new Date().toLocaleString('es-MX')),
            leyenda: get('receipt-leyenda', 'Centro de atención a clientes GestoPago (800-GESTOPAGO)')
        };
    },

    downloadReceiptPdf() {
        try {
            const data = this._collectReceiptFields();
            const safeFolio = (data.folio || 'TX-COMPROBANTE').replace(/[^A-Za-z0-9_-]/g, '_');
            const filename = `Comprobante_${safeFolio}.pdf`;

            const pdfBytes = this.buildReceiptPdfBytes(data);

            // Si estamos dentro de la APK nativa Android (AndroidBridge disponible), guardar en Descargas y abrir
            if (typeof window.AndroidBridge !== 'undefined' && typeof window.AndroidBridge.savePdfBase64 === 'function') {
                let binary = '';
                for (let i = 0; i < pdfBytes.length; i++) {
                    binary += String.fromCharCode(pdfBytes[i]);
                }
                const b64 = btoa(binary);
                window.AndroidBridge.savePdfBase64(b64, filename);
                this.showToast(`PDF guardado en Descargas: ${filename}`, 'success');
                return;
            }

            const blob = new Blob([pdfBytes], { type: 'application/pdf' });
            const url = URL.createObjectURL(blob);

            const link = document.createElement('a');
            link.href = url;
            link.download = filename;
            link.style.display = 'none';
            document.body.appendChild(link);
            link.click();
            document.body.removeChild(link);
            setTimeout(() => URL.revokeObjectURL(url), 5000);

            this.showToast(`PDF descargado: ${filename}`, 'success');
        } catch (err) {
            console.error('Error al generar PDF:', err);
            this.showToast('No fue posible descargar el PDF automáticamente. Usa Imprimir -> Guardar como PDF.', 'error');
        }
    },

    _buildShareSummaryText(data) {
        return `✦ COMPROBANTE DIGITAL GESTOPAGO ✦\n`
            + `Folio: ${data.folio}\n`
            + `Estatus: ${data.estatus}\n`
            + `Servicio: ${data.srv} - ${data.prod}\n`
            + `Referencia: ${data.ref}\n`
            + `Autorización: ${data.aut}\n`
            + `${data.montoLabel} ${data.monto}\n`
            + `Fecha: ${data.fecha}\n`
            + `Detalle: ${data.mensajeDetalle || data.razon || 'Operación registrada'}\n`
            + `Aclaraciones: Soporte oficial GestoPago (800-GESTOPAGO)`;
    },

    _copyTextFallback(text) {
        const ta = document.createElement('textarea');
        ta.value = text;
        ta.setAttribute('readonly', '');
        ta.style.position = 'fixed';
        ta.style.opacity = '0';
        document.body.appendChild(ta);
        ta.select();
        let ok = false;
        try {
            ok = document.execCommand('copy');
        } catch (_) {
            ok = false;
        }
        document.body.removeChild(ta);
        return ok;
    },

    async shareReceipt() {
        const data = this._collectReceiptFields();
        const text = this._buildShareSummaryText(data);
        this.lastShareText = text;
        this.lastShareTitle = `Comprobante GestoPago - ${data.folio}`;

        const preview = document.getElementById('share-receipt-preview');
        if (preview) preview.value = text;

        const waBtn = document.getElementById('btn-share-whatsapp');
        if (waBtn) waBtn.href = `https://wa.me/?text=${encodeURIComponent(text)}`;

        const suEnc = encodeURIComponent(this.lastShareTitle);
        const bodyEnc = encodeURIComponent(text);

        const mailBtn = document.getElementById('btn-share-email');
        if (mailBtn) {
            mailBtn.href = `https://mail.google.com/mail/?view=cm&fs=1&su=${suEnc}&body=${bodyEnc}`;
        }

        const outlookBtn = document.getElementById('btn-share-outlook');
        if (outlookBtn) {
            outlookBtn.href = `https://outlook.live.com/mail/0/deeplink/compose?subject=${suEnc}&body=${bodyEnc}`;
        }

        const mailtoBtn = document.getElementById('btn-share-mailto');
        if (mailtoBtn) {
            mailtoBtn.href = `mailto:?subject=${suEnc}&body=${bodyEnc}`;
        }

        const nativeBtn = document.getElementById('btn-share-native');
        if (nativeBtn) {
            const hasNativeShare = (typeof navigator.share === 'function')
                || (typeof window.AndroidBridge !== 'undefined' && typeof window.AndroidBridge.shareText === 'function');
            if (hasNativeShare) nativeBtn.classList.remove('hidden');
            else nativeBtn.classList.add('hidden');
        }

        const copyBtn = document.getElementById('btn-share-copy');
        if (copyBtn) {
            copyBtn.innerHTML = '<span>📋</span><span>Copiar texto</span>';
        }

        const shareModal = document.getElementById('modal-share-receipt');
        if (shareModal) {
            shareModal.classList.remove('hidden');
        } else {
            await this.copyShareText();
        }
    },

    closeShareModal() {
        document.getElementById('modal-share-receipt')?.classList.add('hidden');
    },

    async copyShareText() {
        const text = this.lastShareText || this._buildShareSummaryText(this._collectReceiptFields());
        let copied = false;
        if (navigator.clipboard && navigator.clipboard.writeText) {
            try {
                await navigator.clipboard.writeText(text);
                copied = true;
            } catch (_) {
                copied = this._copyTextFallback(text);
            }
        } else {
            copied = this._copyTextFallback(text);
        }

        const copyBtn = document.getElementById('btn-share-copy');
        if (copied) {
            if (copyBtn) copyBtn.innerHTML = '<span>✓</span><span>¡Copiado!</span>';
            this.showToast('Resumen de ticket copiado al portapapeles', 'success');
        } else {
            this.showToast('Selecciona el texto de arriba y pulsa Ctrl+C para copiar', 'info');
        }
    },

    async nativeShareReceipt() {
        const text = this.lastShareText || this._buildShareSummaryText(this._collectReceiptFields());
        const title = this.lastShareTitle || 'Comprobante Digital GestoPago';
        if (typeof window.AndroidBridge !== 'undefined' && typeof window.AndroidBridge.shareText === 'function') {
            window.AndroidBridge.shareText(text, title);
            this.closeShareModal();
            return;
        }
        if (typeof navigator.share !== 'function') {
            await this.copyShareText();
            return;
        }
        try {
            await navigator.share({ title, text });
            this.closeShareModal();
        } catch (err) {
            if (err && err.name !== 'AbortError') {
                await this.copyShareText();
            }
        }
    },

    showToast(msg, type = 'info') {
        const toast = document.createElement('div');
        const icon = type === 'success' ? '✦' : (type === 'error' ? '✕' : 'ℹ');
        const bgStyle = type === 'success' 
            ? 'bg-gradient-to-r from-emerald-500 to-teal-600 text-white shadow-emerald-500/30'
            : (type === 'error'
                ? 'bg-gradient-to-r from-rose-500 to-pink-600 text-white shadow-rose-500/30'
                : 'bg-gradient-to-r from-violet-600 to-indigo-600 text-white shadow-violet-500/30');
        toast.className = `fixed bottom-6 right-6 z-[100] px-4 py-3 rounded-2xl text-xs font-bold shadow-xl flex items-center space-x-2.5 transition-all transform animate-cute-pop ${bgStyle}`;
        toast.innerHTML = `<span class="text-sm font-black">${icon}</span><span class="font-jakarta">${msg}</span>`;
        document.body.appendChild(toast);
        setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transform = 'translateY(10px) scale(0.95)';
            setTimeout(() => toast.remove(), 300);
        }, 3800);
    }
};

window.AppUI = AppUI;
document.addEventListener('DOMContentLoaded', () => AppUI.init());

